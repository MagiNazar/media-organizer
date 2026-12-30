package app.nazar.media.preview;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Locale;
import static app.nazar.media.preview.Main.*;

final class MediaEdit {
 final Viewer v;
 final Main a;
 final Item item;
 final TextView label;
 final RectF box=new RectF(.1f,.1f,.9f,.9f),image=new RectF();
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 int drag;
 float px,py;
 int start,end,duration;
 long syncUs;
 boolean playing;
 SeekBar first,last;
 TextView save,watch;
 MediaEdit(Viewer viewer){
   v=viewer;a=v.a;item=v.item;
   label=a.label("",14,WHITE);label.setGravity(Gravity.CENTER);v.tools.addView(label);
 }
 void buttons(){
   LinearLayout row=a.box(true);v.tools.addView(row);
   v.cell(row,a.btn("Cancel",()->{if(!v.saving){stop();v.editor(false);}}));
   if(item.video){watch=a.btn("Preview",this::preview);v.cell(row,watch);}
   else v.cell(row,a.btn("Reset",()->{if(!v.saving){box.set(0,0,1,1);v.canvas.invalidate();}}));
   save=a.primary("Save copy",()->{if(!v.saving){stop();if(item.video)locateStart();else confirm();}});
   v.cell(row,save);
 }
 void crop(){
   v.canvas.cropper=this;
   label.setText("Drag corners to crop or move the box");
   buttons();v.editor(true);
 }
 void overlay(Canvas c){
   Bitmap b=v.canvas.one;
   float s=Math.min(c.getWidth()/(float)b.getWidth(),c.getHeight()/(float)b.getHeight());
   float dx=(c.getWidth()-b.getWidth()*s)/2,dy=(c.getHeight()-b.getHeight()*s)/2;
   image.set(dx,dy,c.getWidth()-dx,c.getHeight()-dy);
   RectF r=new RectF(dx+box.left*image.width(),dy+box.top*image.height(),dx+box.right*image.width(),dy+box.bottom*image.height());
   paint.setStyle(Paint.Style.FILL);paint.setColor(0x99000000);
   c.save();c.clipOutRect(r);c.drawRect(image,paint);c.restore();
   paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(a.dp(2));c.drawRect(r,paint);
   paint.setStyle(Paint.Style.FILL);
   for(float x:new float[]{r.left,r.right})for(float y:new float[]{r.top,r.bottom})c.drawCircle(x,y,a.dp(6),paint);
 }
 float clamp(float n,float lo,float hi){return Math.min(hi,Math.max(lo,n));}
 boolean touch(MotionEvent e){
   if(image.isEmpty()||v.saving)return true;
   float x=(e.getX()-image.left)/image.width(),y=(e.getY()-image.top)/image.height();
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
     px=x;py=y;
     float l=Math.abs(x-box.left),r=Math.abs(x-box.right),t=Math.abs(y-box.top),b=Math.abs(y-box.bottom);
     drag=(Math.min(l,r)*image.width()<a.dp(24)?(l<r?1:2):0)|(Math.min(t,b)*image.height()<a.dp(24)?(t<b?4:8):0);
     if(drag==0&&!box.contains(x,y))drag=-1;
   }else if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&drag>=0){
     if(drag==0)box.offset(clamp(x-px,-box.left,1-box.right),clamp(y-py,-box.top,1-box.bottom));
     if((drag&1)!=0)box.left=clamp(x,0,box.right-.04f);
     if((drag&2)!=0)box.right=clamp(x,box.left+.04f,1);
     if((drag&4)!=0)box.top=clamp(y,0,box.bottom-.04f);
     if((drag&8)!=0)box.bottom=clamp(y,box.top+.04f,1);
     px=x;py=y;v.canvas.invalidate();
   }
   return true;
 }
 String stamp(long ms){return String.format(Locale.US,"%d:%02d.%03d",ms/60000,ms/1000%60,ms%1000);}
 void range(){label.setText("Start "+stamp(start)+"   ·   End "+stamp(end));}
 void trim(){
   duration=end=v.video.getDuration();
   if(duration<500){a.note("Clip must be at least half a second.");return;}
   start=Math.min(Math.max(0,v.video.getCurrentPosition()),end-500);
   first=slider(true);last=slider(false);buttons();range();v.editor(true);
 }
 SeekBar slider(boolean from){
   SeekBar s=new SeekBar(a);s.setMax(duration);s.setProgress(from?start:end);
   s.setContentDescription(from?"Clip start":"Clip end");s.setMinimumHeight(a.dp(38));v.tools.addView(s);
   s.setOnSeekBarChangeListener(new Viewer.Change(){
     public void onProgressChanged(SeekBar bar,int n,boolean user){
       if(!user||v.saving)return;
       stop();if(from)start=Math.min(n,end-500);else end=Math.max(n,start+500);
       s.setProgress(from?start:end);range();
       if(v.player!=null)v.player.seekTo(from?start:end-1,MediaPlayer.SEEK_CLOSEST);
     }
   });return s;
 }
 final Runnable check=new Runnable(){public void run(){
   if(!playing||!v.editing||!v.dialog.isShowing())return;
   if(v.video.getCurrentPosition()>=end||!v.video.isPlaying())stop();
   else v.handler.postDelayed(this,35);
 }};
 void stop(){
   if(!item.video)return;
   playing=false;v.handler.removeCallbacks(check);v.video.pause();watch.setText("Preview");
 }
 void preview(){
   if(playing){stop();return;}
   if(v.saving||v.player==null)return;
   v.player.seekTo(start,MediaPlayer.SEEK_CLOSEST);playing=true;watch.setText("Pause");v.video.start();v.handler.postDelayed(check,150);
 }
 void lock(boolean b){
   v.saving=b;save.setEnabled(!b);
   if(first!=null){first.setEnabled(!b);last.setEnabled(!b);}
 }
 int track(MediaExtractor e,String prefix){
   for(int i=0;i<e.getTrackCount();i++)if(e.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith(prefix))return i;
   return -1;
 }
 void locateStart(){
   lock(true);label.setText("Checking video keyframes…");
   a.worker.execute(()->{
     MediaExtractor e=new MediaExtractor();
     try{
       e.setDataSource(a,item.uri,null);e.selectTrack(track(e,"video/"));
       e.seekTo(start*1000L,MediaExtractor.SEEK_TO_NEXT_SYNC);
       long pos=e.getSampleTime();
       if(pos<0||pos<start*1000L||end*1000L-pos<100000)throw new IOException();
       a.runOnUiThread(()->{if(v.dialog.isShowing()){syncUs=pos;lock(false);range();confirm();}});
     }catch(Exception ex){fail("No usable keyframe in this range. Try an earlier start or a longer clip.");}
     finally{e.release();}
   });
 }
 void fail(String msg){a.runOnUiThread(()->{if(v.dialog.isShowing()){lock(false);label.setText(msg);}});}
 void confirm(){
   String note=item.video?"MP4 from "+stamp(syncUs/1000)+" to "+stamp(end)+". The start uses the next video keyframe. Only the main video and first audio track are included.":"Save this crop as a static PNG? Large crops are scaled to fit 12 MP and 4,096 pixels per side.";
   new AlertDialog.Builder(a).setTitle("Save a separate copy?").setMessage(note+"\n\nThe original stays unchanged. The copy is saved immediately to "+folder()+" outside session review.")
     .setPositiveButton("Save copy",(d,i)->{lock(true);label.setText("Saving…");a.worker.execute(this::export);})
     .setNegativeButton("Cancel",null).show();
 }
 String folder(){return (item.video?"Movies":"Pictures")+"/Media Organizer/";}
 void export(){
   Uri out=null;ContentResolver cr=a.getContentResolver();
   try{
     boolean movie=item.video;
     ContentValues cv=new ContentValues();
     cv.put("_display_name",(movie?"Clip-":"Crop-")+System.currentTimeMillis()+(movie?".mp4":".png"));
     cv.put("relative_path",folder());cv.put("mime_type",movie?"video/mp4":"image/png");cv.put("is_pending",1);
     out=cr.insert(movie?MediaStore.Video.Media.getContentUri("external_primary"):MediaStore.Images.Media.getContentUri("external_primary"),cv);
     if(out==null)throw new IOException();
     if(movie)writeClip(out);else writeImage(out);
     cv.clear();cv.put("is_pending",0);
     if(cr.update(out,cv,null,null)!=1)throw new IOException();
     out=null;
     a.runOnUiThread(()->{if(!a.isDestroyed()){a.note("Copy saved in "+folder());if(v.dialog.isShowing()){lock(false);v.editor(false);}}});
   }catch(Exception|OutOfMemoryError e){String code=e.getClass().getSimpleName();
     for(StackTraceElement line:e.getStackTrace())if(line.getClassName().equals(MediaEdit.class.getName())){code+=" "+line.getLineNumber();break;}
     fail("Could not save. Check space and format. Original unchanged. ("+code+")");}
   finally{if(out!=null)try{cr.delete(out,"is_pending=1",null);}catch(Exception ignored){}}
 }
 void writeImage(Uri out)throws IOException{
   ContentResolver cr=a.getContentResolver();
   Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(cr,item.uri),(d,info,src)->{
     d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
     int w=info.getSize().getWidth(),h=info.getSize().getHeight();
     double cw=w*box.width(),ch=h*box.height();
     double f=Math.min(1,Math.min(4096/Math.max(cw,ch),Math.sqrt(12000000/(cw*ch))));
     int tw=Math.max(1,(int)(w*f)),th=Math.max(1,(int)(h*f));
     d.setTargetSize(tw,th);
     int l=Math.max(0,(int)(box.left*tw)),t=Math.max(0,(int)(box.top*th));
     d.setCrop(new Rect(l,t,Math.min(tw,Math.max(l+1,Math.round(box.right*tw))),Math.min(th,Math.max(t+1,Math.round(box.bottom*th)))));
   });
   try(OutputStream stream=cr.openOutputStream(out)){if(!b.compress(Bitmap.CompressFormat.PNG,100,stream))throw new IOException();}
   finally{b.recycle();}
 }
 void writeClip(Uri out)throws IOException{
   MediaExtractor e=new MediaExtractor();
   try(ParcelFileDescriptor fd=a.getContentResolver().openFileDescriptor(out,"rw")){
     e.setDataSource(a,item.uri,null);
     int video=track(e,"video/"),audio=track(e,"audio/");
     MediaFormat vf=e.getTrackFormat(video);
     MediaMuxer mux=new MediaMuxer(fd.getFileDescriptor(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
     try{
       if(vf.containsKey(MediaFormat.KEY_ROTATION))mux.setOrientationHint(vf.getInteger(MediaFormat.KEY_ROTATION));
       int vt=mux.addTrack(vf),at=audio<0?-1:mux.addTrack(e.getTrackFormat(audio));
       mux.start();
       e.selectTrack(video);
       if(audio>=0)e.selectTrack(audio);
       e.seekTo(syncUs,MediaExtractor.SEEK_TO_CLOSEST_SYNC);
       MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();ByteBuffer buf=ByteBuffer.allocateDirect(1024*1024);
       int frames=0;
       // AAC priming samples can have negative timestamps before the first video frame.
       while(e.getSampleTrackIndex()>=0&&e.getSampleTime()<end*1000L){
         if(Thread.currentThread().isInterrupted())throw new IOException();
         long time=e.getSampleTime()-syncUs;
         if(time>=0){
           long n=e.getSampleSize();int flags=e.getSampleFlags();
           if(n<=0||n>32*1024*1024||(flags&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)throw new IOException();
           if(n>buf.capacity())buf=ByteBuffer.allocateDirect((int)n);
           buf.clear();if(e.readSampleData(buf,0)!=n)throw new IOException();
           boolean picture=e.getSampleTrackIndex()==video;
           if(picture&&frames==0&&(time!=0||(flags&MediaExtractor.SAMPLE_FLAG_SYNC)==0))throw new IOException();
           info.set(0,(int)n,time,(flags&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
           mux.writeSampleData(picture?vt:at,buf,info);if(picture)frames++;
         }
         if(!e.advance())break;
       }
       if(frames==0)throw new IOException();
       mux.stop();
     }finally{mux.release();}
   }finally{e.release();}
 }
}

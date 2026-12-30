package app.nazar.media.preview;
import android.app.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static app.nazar.media.preview.Main.*;

final class Viewer {
 final Main a;
 Dialog dialog;
 Item item,other;
 LinearLayout root,controls,head;
 VideoView video;
 int resumeAt=1;
 void pauseForSwitch(){
   if(video!=null&&player!=null){
     resumeAt=Math.max(1,video.getCurrentPosition());
     video.pause();visible(true);
   }
 }
 MediaPlayer player;
 boolean muted,held,hidden,full;
 float speed=1;
 TextView time,rate,play;
 SeekBar seek;
 TextView expand;
 LinearLayout decisions,tools;
 boolean landscape,editing,saving;
 CanvasView canvas;
 LinearLayout centered(){
   LinearLayout row=a.box(true);row.setGravity(Gravity.CENTER);controls.addView(row);return row;
 }
 void cell(LinearLayout row,TextView t){
   t.setPadding(0,0,0,0);t.setTextSize(13);t.setGravity(Gravity.CENTER);a.flex(row,t);
 }
 void rotate(int orientation){
   boolean next=orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
   if(next==landscape)return;
   landscape=next;
   if(video!=null&&!editing)fullscreen(next);
 }
 void positionControls(WindowInsets insets){
   Insets safe=insets==null?Insets.NONE:insets.getInsetsIgnoringVisibility(
     WindowInsets.Type.navigationBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.mandatorySystemGestures());
   int margin=a.dp(10);
   if(full)root.setPadding(0,0,0,0);
   else root.setPadding(safe.left+margin,Math.max(safe.top,a.dp(16)),safe.right+margin,
     safe.bottom+a.dp(item.video?20:32));
 }
 void fullscreen(boolean value){
   full=value;expand.setText(full?"Exit full":"Full");
   positionControls(root.getRootWindowInsets());
   WindowInsetsController bars=root.getWindowInsetsController();
   if(bars!=null){
     bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
     if(full)bars.hide(WindowInsets.Type.systemBars());else bars.show(WindowInsets.Type.navigationBars());
   }
   visible(!full);
 }
 void editor(boolean start){
   editing=start;handler.removeCallbacks(hide);
   if(video!=null){video.pause();fullscreen(!start&&landscape);}
   if(canvas!=null){canvas.zoom=1;canvas.dx=canvas.dy=0;canvas.invalidate();}
   head.setVisibility(start||full?8:0);
   if(decisions!=null)decisions.setVisibility(start||full?8:0);
   tools.setVisibility(start?0:8);
   if(start)controls.setVisibility(0);
   if(canvas!=null&&canvas.detail)canvas.toggleDetail();
   if(quality!=null)quality.setVisibility(start||!reduced?8:0);
   for(int i=0;i<controls.getChildCount();i++){
     View v=controls.getChildAt(i);
     if(v!=tools&&v!=decisions)v.setVisibility(start?8:0);
   }
 }
 void startEdit(){
   if(saving||editing)return;
   if(item.video&&player==null||!item.video&&canvas.one==null){a.note("Wait for the preview to load");return;}
   tools.removeAllViews();
   if(item.video)new MediaEdit(this).trim();else new MediaEdit(this).crop();
 }

 final Handler handler=new Handler(Looper.getMainLooper());
 Viewer(Main a){this.a=a;}
 void open(Item x,Item y){
   item=x;other=y;
   dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
   a.preview=dialog;a.viewer=this;dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
   dialog.getWindow().setDecorFitsSystemWindows(false);
   root=a.box(false);root.setBackgroundColor(BG);
   root.setOnApplyWindowInsetsListener((view,insets)->{positionControls(insets);return insets;});
   head=a.box(true);root.addView(head);
   if(y!=null){
     head.setOrientation(LinearLayout.VERTICAL);
     LinearLayout top=a.box(true);head.addView(top);
     detailsButton=a.statsButton(()->{changedStats=true;refreshHeaders();});a.flex(top,detailsButton);top.addView(a.btn("Done",dialog::dismiss));
     headers=a.box(true);head.addView(headers);refreshHeaders();
   }else{
   TextView name=a.label(x.name,15,WHITE);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);a.flex(head,name);
   if(y==null)head.addView(a.btn(x.video?"Trim":"Crop",this::startEdit));
   head.addView(a.btn("Info",()->info(x)));head.addView(a.btn("Done",dialog::dismiss));
   }
   controls=a.box(false);
   if(x.video)movie();else photo();
   if(a.rounds==null&&y==null){
     LinearLayout row=decisions=centered();
     if(a.left)row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
     String[] names={"Keep","Discard","Favorite","Later"};
     for(int i:new int[]{0,2,3,1}){
       int k=i;cell(row,a.btn(names[i],()->{if(a.decide(Collections.singletonList(x),k,"")){dialog.dismiss();a.refresh();}}));
     }
     cell(row,a.btn("More",()->{dialog.dismiss();a.choices(Collections.singletonList(x));}));
     cell(row,a.btn("Undo",()->{a.undo();dialog.dismiss();a.refresh();}));
   }
   tools=a.box(false);tools.setVisibility(8);controls.addView(tools);
   root.addView(controls);dialog.setContentView(root);
   dialog.setOnDismissListener(d->{if(canvas!=null)canvas.generation++;handler.removeCallbacksAndMessages(null);if(video!=null)video.stopPlayback();if(a.preview==dialog){a.preview=null;a.viewer=null;if(changedStats&&a.rounds!=null&&a.rounds.mode==13&&!a.rounds.summary)a.rounds.draw();}});
   dialog.setOnKeyListener((d,k,e)->{
     if(k!=KeyEvent.KEYCODE_BACK||!editing)return false;
     if(e.getAction()==KeyEvent.ACTION_UP&&!saving)editor(false);return true;
   });
   dialog.show();root.post(()->{if(dialog.isShowing())rotate(a.getResources().getConfiguration().orientation);});
 }
 LinearLayout headers;
 TextView overlay,splitMode,instructions;
 SeekBar compareSlider;
 boolean changedStats;
 TextView detailsButton;
 void refreshHeaders(){
   headers.removeAllViews();
   for(Item photo:new Item[]{item,other}){
     LinearLayout block=a.box(false);a.flex(headers,block);
     String side=photo==item?"A":"B";
     TextView name=a.label(photo.name,14,WHITE);name.setGravity(Gravity.CENTER);name.setSingleLine();
     name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
     block.addView(name);block.addView(a.photoStats(photo,photo==item?other:item));
     block.addView(a.btn(side+" info",()->info(photo)));
   }
   detailsButton.setText(a.showStats?"Hide details":"Show details");
 }
 void comparison(boolean over){
   canvas.overlayMode=over;
   overlay.setBackground(a.bg(over?CARD:BG));splitMode.setBackground(a.bg(!over?CARD:BG));
   overlay.setSelected(over);splitMode.setSelected(!over);
   compareSlider.setVisibility(over?View.VISIBLE:View.GONE);
   instructions.setText(over?"Drag the divider to reveal A on the left and B on the right.":"Pinch to zoom both photos. Drag while zoomed to move them together.");
   canvas.invalidate();
 }
 final Map<Item,String> sizes=new HashMap<>();
 void info(Item x){
   String details=sizes.getOrDefault(x,"Original  "+x.width+" × "+x.height);
   if(!x.video)details+="\n\nTo save memory, previews are limited to 4,096 pixels per side and "+(other==null?"12 MP for one photo.":"6 MP per photo when comparing.")+" For reduced images, open one photo and tap Full detail to inspect original pixels. Your original is unchanged.";
   new AlertDialog.Builder(a).setTitle(x.name).setMessage(x.path+"\n"+Logic.size(x.bytes)+" · "+new Date(x.time)+"\n"+details+(a.locked(x)?"\nProtected":"")).setPositiveButton("OK",null).show();
 }
 TextView quality;
 boolean reduced;
 void photo(){
   TextView hint=quality=other==null?a.btn("Full detail",()->canvas.toggleDetail()):a.label("Reduced previews · Open a single photo for full detail",13,MINT);
   hint.setVisibility(View.GONE);root.addView(hint);
   canvas=new CanvasView();a.flex(root,canvas);
   if(other!=null){
     instructions=a.label("",13,WHITE);instructions.setGravity(Gravity.CENTER);controls.addView(instructions);
     compareSlider=new SeekBar(a);compareSlider.setMax(1000);compareSlider.setProgress(500);
     compareSlider.setContentDescription("Photo divider");compareSlider.setMinimumHeight(a.dp(40));controls.addView(compareSlider);
     compareSlider.setOnSeekBarChangeListener(new Change(){public void onProgressChanged(SeekBar b,int n,boolean user){canvas.divider=n/1000f;canvas.invalidate();}});
     LinearLayout row=a.box(true);controls.addView(row);
     overlay=a.btn("Overlay Comparison",()->comparison(true));a.flex(row,overlay);
     splitMode=a.btn("Split View",()->comparison(false));a.flex(row,splitMode);
     comparison(true);
   }
   a.thumbs.execute(()->{
     for(Item x:new Item[]{item,other}){
       if(x==null)return;
       try{
         int[] original=new int[2];
         Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),x.uri),(d,info,src)->{
           int w=info.getSize().getWidth(),h=info.getSize().getHeight();
           original[0]=w;original[1]=h;
           double cap=Math.min(4096d/Math.max(w,h),Math.sqrt((other==null?12000000d:6000000d)/((double)w*h)));
           if(cap<1)d.setTargetSize(Math.max(1,(int)(w*cap)),Math.max(1,(int)(h*cap)));
         });
         a.runOnUiThread(()->{if(dialog.isShowing()){
           sizes.put(x,"Original  "+original[0]+" × "+original[1]+"\nPreview  "+bitmap.getWidth()+" × "+bitmap.getHeight());
           if(bitmap.getWidth()<original[0]||bitmap.getHeight()<original[1]){
             reduced=true;
             if(other==null){canvas.ow=original[0];canvas.oh=original[1];}
             if(!editing)hint.setVisibility(View.VISIBLE);
           }
           if(x==item)canvas.one=bitmap;else canvas.two=bitmap;canvas.invalidate();}});
       }catch(Exception|OutOfMemoryError e){a.runOnUiThread(()->a.note("Cannot open image"));}
     }
   });
 }
 class CanvasView extends View {
   MediaEdit cropper;
   int ow,oh,generation;
   boolean detail;
   Rect tile;
   Bitmap pixels;
   float nativeZoom(){return Math.max(1f,Math.max(ow/(float)Math.max(1,getWidth()),oh/(float)Math.max(1,getHeight())));}
   void toggleDetail(){
     generation++;detail=!detail;pixels=null;tile=null;
     zoom=detail?nativeZoom():1;dx=dy=0;
     quality.setText(detail?"Loading original…":"Full detail");
     invalidate();
   }
   void loadPixels(Rect wanted){
     if(wanted.equals(tile))return;
     tile=wanted;int token=++generation;
     postDelayed(()->{
       if(token!=generation||!dialog.isShowing())return;
       quality.setText("Loading original…");
       a.thumbs.execute(()->{
         try{
           Bitmap result=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),item.uri),
             (decoder,info,src)->decoder.setCrop(wanted));
           a.runOnUiThread(()->{
             if(token!=generation||!dialog.isShowing())return;
             pixels=result;quality.setText("Full detail  ·  Back to preview");invalidate();
           });
         }catch(Exception|OutOfMemoryError error){a.runOnUiThread(()->{
           if(token==generation&&dialog.isShowing()){toggleDetail();a.note("Could not load original pixels. Showing preview.");}
         });}
       });
     },110);
   }
   Bitmap one,two;float zoom=1,dx,dy,divider=.5f;boolean overlayMode,dragDivider,pinch;
   Paint ink=new Paint(Paint.FILTER_BITMAP_FLAG);
   ScaleGestureDetector scale;GestureDetector gestures;
   CanvasView(){
     super(a);ink.setColor(MINT);
     scale=new ScaleGestureDetector(a,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
       public boolean onScale(ScaleGestureDetector d){pinch=true;zoom=detail?Math.max(nativeZoom(),Math.min(nativeZoom()*6,zoom*d.getScaleFactor())):Math.max(1,Math.min(12,zoom*d.getScaleFactor()));invalidate();return true;}
     });
     gestures=new GestureDetector(a,new GestureDetector.SimpleOnGestureListener(){
       public boolean onDown(MotionEvent e){return true;}
       public boolean onDoubleTap(MotionEvent e){zoom=detail?(zoom>nativeZoom()?nativeZoom():nativeZoom()*2):(zoom==1?3:1);dx=dy=0;invalidate();return true;}
       public boolean onScroll(MotionEvent e,MotionEvent f,float x,float y){
         if(!scale.isInProgress()&&zoom>1){dx-=x;dy-=y;invalidate();}return true;
       }
       public boolean onFling(MotionEvent e,MotionEvent f,float x,float y){
         if(e==null||pinch||zoom>1||other!=null||a.page!=0||Math.abs(x)<Math.abs(y)||Math.abs(e.getX()-f.getX())<a.dp(a.sensitivity))return false;
         int i=a.shown.indexOf(item)+(x<0?1:-1);
         if(i>=0&&i<a.shown.size()){dialog.dismiss();a.preview(a.shown.get(i));}return true;
       }
     });
   }
   public boolean onTouchEvent(MotionEvent e){
     if(editing&&cropper!=null)return cropper.touch(e);
     if(other!=null&&overlayMode){
       int action=e.getActionMasked();
       if(action==MotionEvent.ACTION_DOWN)dragDivider=Math.abs(e.getX()-getWidth()*divider)<a.dp(24);
       if(e.getPointerCount()>1)dragDivider=false;
       if(dragDivider){
         if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)
           compareSlider.setProgress(Math.round(1000*e.getX()/Math.max(1,getWidth())));
         if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)dragDivider=false;
         if(action!=MotionEvent.ACTION_DOWN)return true;
       }
     }
     if(e.getAction()==0)pinch=false;
     scale.onTouchEvent(e);gestures.onTouchEvent(e);return true;
   }
   void drawPhoto(Canvas c,Bitmap b,float x,float w){
     if(b==null)return;
     float h=getHeight(),s=Math.min(w/b.getWidth(),h/b.getHeight())*zoom;
     float mx=Math.max(0,(s*b.getWidth()-w)/2),my=Math.max(0,(s*b.getHeight()-h)/2);
     float l=x+(w-s*b.getWidth())/2+Math.max(-mx,Math.min(mx,dx));
     float t=(h-s*b.getHeight())/2+Math.max(-my,Math.min(my,dy));
     c.save();c.clipRect(x,0,x+w,h);c.drawBitmap(b,null,new RectF(l,t,l+s*b.getWidth(),t+s*b.getHeight()),ink);c.restore();
   }
   protected void onDraw(Canvas c){
     float w=getWidth();
     if(detail&&w>0&&getHeight()>0){
       float scale=Math.max(1,zoom/nativeZoom()),h=getHeight();
       float mx=Math.max(0,(ow*scale-w)/2),my=Math.max(0,(oh*scale-h)/2);
       dx=Math.max(-mx,Math.min(mx,dx));dy=Math.max(-my,Math.min(my,dy));
       float left=(w-ow*scale)/2+dx,top=(h-oh*scale)/2+dy;
       c.drawBitmap(one,null,new RectF(left,top,left+ow*scale,top+oh*scale),ink);
       Rect wanted=new Rect(Math.max(0,(int)(-left/scale)),Math.max(0,(int)(-top/scale)),
         Math.min(ow,(int)Math.ceil((w-left)/scale)),Math.min(oh,(int)Math.ceil((h-top)/scale)));
       if(!wanted.equals(tile))pixels=null;
       loadPixels(wanted);
       if(pixels!=null)c.drawBitmap(pixels,null,new RectF(left+tile.left*scale,top+tile.top*scale,left+tile.right*scale,top+tile.bottom*scale),ink);
     }else if(other==null){drawPhoto(c,one,0,w);if(editing&&cropper!=null)cropper.overlay(c);}
     else if(!overlayMode){drawPhoto(c,one,0,w/2);drawPhoto(c,two,w/2,w/2);}
     else{
       float x=w*divider,y=getHeight()/2f;
       c.save();c.clipRect(0,0,x,getHeight());drawPhoto(c,one,0,w);c.restore();
       c.save();c.clipRect(x,0,w,getHeight());drawPhoto(c,two,0,w);c.restore();
       ink.setColor(BG);c.drawRect(x-a.dp(2),0,x+a.dp(2),getHeight(),ink);
       ink.setColor(MINT);c.drawRect(x-a.dp(1),0,x+a.dp(1),getHeight(),ink);
       c.drawCircle(x,y,a.dp(14),ink);ink.setColor(BG);ink.setTextAlign(Paint.Align.CENTER);
       ink.setTextSize(a.dp(19));c.drawText("↔",x,y+a.dp(6),ink);
     }
   }
 }
 static class Change implements SeekBar.OnSeekBarChangeListener {
   public void onProgressChanged(SeekBar b,int n,boolean u){}
   public void onStartTrackingTouch(SeekBar b){}
   public void onStopTrackingTouch(SeekBar b){}
 }
 final Runnable hide=()->{if(!editing&&video.isPlaying())visible(false);};
 void visible(boolean show){
   if(decisions!=null)decisions.setVisibility(full||editing?8:0);
   hidden=!show;head.setVisibility(show&&!full?0:8);controls.setVisibility(show?0:8);
   handler.removeCallbacks(hide);if(show&&!editing)handler.postDelayed(hide,3800);
 }
 void toggle(){
   if(player==null)return;
   if(video.isPlaying())video.pause();else video.start();visible(true);
 }
 void speed(float value){
   if(player==null)return;
   boolean playing=video.isPlaying();
   try{player.setPlaybackParams(player.getPlaybackParams().setSpeed(value));if(!playing)player.pause();rate.setText(value+"×");if(!held)speed=value;}
   catch(Exception e){a.note("Unsupported playback speed");}
   visible(true);
 }
 void jump(int delta){
   if(player!=null)video.seekTo(Logic.skip(video.getCurrentPosition(),delta,video.getDuration()));visible(true);
 }
 String stamp(int ms){return String.format(Locale.US,"%d:%02d",ms/60000,ms/1000%60);}
 void movie(){
   video=new VideoView(a);FrameLayout area=new FrameLayout(a);area.setBackgroundColor(Color.BLACK);
   area.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));a.flex(root,area);
   seek=new SeekBar(a);controls.addView(seek);time=a.label("",13,MUTE);time.setGravity(Gravity.CENTER);controls.addView(time);
   seek.setOnSeekBarChangeListener(new Change(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user&&player!=null){video.seekTo(n);visible(true);}}});
   LinearLayout transport=centered();
   cell(transport,a.btn("−30s",()->jump(-30000)));cell(transport,a.btn("−10s",()->jump(-10000)));
   play=a.btn("Play",this::toggle);play.setBackground(a.bg(CARD));cell(transport,play);
   cell(transport,a.btn("+10s",()->jump(10000)));cell(transport,a.btn("+30s",()->jump(30000)));
   LinearLayout row=centered();if(a.left)row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
   rate=a.btn("1×",()->{
     String[] speeds={"0.25","0.5","0.75","1","1.25","1.5","2","2.5","3"};
     new AlertDialog.Builder(a).setItems(speeds,(d,i)->speed(Float.parseFloat(speeds[i]))).show();
   });cell(row,rate);
   cell(row,a.button("Mute",v->{if(player!=null){muted=!muted;float n=muted?0:1;player.setVolume(n,n);((TextView)v).setText(muted?"Unmute":"Mute");visible(true);}}));
   expand=a.btn("Full",()->fullscreen(!full));cell(row,expand);
   GestureDetector taps=new GestureDetector(a,new GestureDetector.SimpleOnGestureListener(){
     public boolean onDown(MotionEvent e){return true;}
     public boolean onSingleTapConfirmed(MotionEvent e){if(hidden)visible(true);else toggle();return true;}
     public boolean onDoubleTap(MotionEvent e){jump(e.getX()<area.getWidth()/2?-10000:10000);return true;}
     public void onLongPress(MotionEvent e){if(video.isPlaying()){held=true;speed(2);}}
   });
   ScaleGestureDetector pinch=new ScaleGestureDetector(a,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
     public boolean onScale(ScaleGestureDetector d){float s=Math.max(1,Math.min(4,video.getScaleX()*d.getScaleFactor()));video.setScaleX(s);video.setScaleY(s);return true;}
   });
   View touch=new View(a);area.addView(touch,-1,-1);
   touch.setOnTouchListener((v,e)->{if(editing)return true;pinch.onTouchEvent(e);taps.onTouchEvent(e);if(held&&(e.getAction()==1||e.getAction()==3)){held=false;speed(speed);}return true;});
   video.setOnErrorListener((m,w,e)->{player=null;a.note("Cannot play this video");visible(true);return true;});
   video.setOnCompletionListener(m->{if(!editing)visible(true);});
   video.setOnPreparedListener(m->{player=m;seek.setMax(video.getDuration());video.seekTo(resumeAt);if(muted)m.setVolume(0,0);if(speed!=1)speed(speed);});
   video.setVideoURI(item.uri);
   handler.post(new Runnable(){public void run(){
     if(player!=null){int n=video.getCurrentPosition();if(!seek.isPressed())seek.setProgress(n);
       time.setText(stamp(n)+" / "+stamp(video.getDuration()));play.setText(video.isPlaying()?"Pause":"Play");}
     handler.postDelayed(this,300);
   }});
 }
}

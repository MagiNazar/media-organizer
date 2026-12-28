package app.nazar.media.preview;
import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.util.Size;
import java.util.*;
import java.util.concurrent.*;
import static android.Manifest.permission.*;
import static app.nazar.media.preview.Logic.*;

public class Main extends Activity {
 static final int BG=0xff0e191f,CARD=0xff1c3038,MINT=0xff86ead0,WHITE=0xfff3f8fa,MUTE=0xffaec3ca;
 static class Item {
   Uri uri; String name,path,mime; boolean video; long bytes,seconds,time;
 }
 ArrayList<Item> all=new ArrayList<>(), shown=new ArrayList<>();
 HashSet<Uri> chosen=new HashSet<>();
 ExecutorService worker=Executors.newSingleThreadExecutor(),thumbs=Executors.newFixedThreadPool(2);
 TextView headline,sub,status,action,access,clear;
 TextView[] tabs=new TextView[4];
 LinearLayout filters,home;
 FrameLayout frame;
 TextView play;
 Rounds rounds;
 Dialog preview;
 void show(View v){frame.removeAllViews();frame.addView(v);}
 void reset(){
   gen++;if(preview!=null)preview.dismiss();
   if(rounds!=null)rounds.close();
   all.clear();shown.clear();chosen.clear();reviewing=false;filter=0;busy=false;
   list.setAdapter(rows);show(home);render();
 }
 protected void onStop(){reset();super.onStop();}
 
 ListView list;
 Rows rows=new Rows();
 int filter; volatile int gen;
 boolean reviewing,busy;
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 GradientDrawable bg(int color){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(14));return g;}
 LinearLayout box(boolean horiz){
   LinearLayout l=new LinearLayout(this);l.setOrientation(horiz?0:1);l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 void flex(LinearLayout parent,View v){
   parent.addView(v,parent.getOrientation()==0?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,0,1));
 }
 TextView label(String s,int sp,int color){
   TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);return t;
 }
 TextView button(String s,View.OnClickListener click){
   TextView t=label(s,14,MINT);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setPadding(dp(9),0,dp(9),0);t.setOnClickListener(click);t.setFocusable(true);return t;
 }
 public void onCreate(Bundle b){
   super.onCreate(b);
   getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
   frame=new FrameLayout(this);frame.setBackgroundColor(BG);
   home=box(false);LinearLayout root=home;root.setBackgroundColor(BG);
   getWindow().setDecorFitsSystemWindows(false);
   frame.setOnApplyWindowInsetsListener((v,w)->{
     Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
     v.setPadding(i.left+dp(14),i.top+dp(4),i.right+dp(14),i.bottom+dp(10));return w;});
   LinearLayout top=box(true);flex(top,label("MEDIA  /  03",13,MINT));
   access=button("Media access",v->permissions());top.addView(access);
   top.addView(button("End",v->{reset();finishAndRemoveTask();}));root.addView(top);
   headline=label("",26,WHITE);headline.setTypeface(Typeface.DEFAULT_BOLD);root.addView(headline);
   sub=label("",14,MUTE);sub.setPadding(0,dp(4),0,dp(12));root.addView(sub);
   play=button("Start a quest    →",v->{rounds=new Rounds(this);rounds.menu();});
   play.setBackground(bg(MINT));play.setTextColor(BG);root.addView(play);
   filters=box(true);String[] labels={"All","Videos","Photos","Screenshots"};
   for(int j=0;j<4;j++){final int k=j;tabs[j]=button(labels[j],v->{filter=k;render();list.setSelection(0);});filters.addView(tabs[j]);}
   HorizontalScrollView bar=new HorizontalScrollView(this);bar.addView(filters);root.addView(bar);
   status=label("",13,MUTE);status.setPadding(0,dp(10),0,dp(6));root.addView(status);
   list=new ListView(this);list.setAdapter(rows);list.setDividerHeight(dp(6));flex(root,list);
   LinearLayout foot=box(true);foot.setPadding(0,dp(8),0,0);
   clear=button("Clear",v->{if(reviewing)reviewing=false;else chosen.clear();render();});
   foot.addView(clear);action=button("",v->{
     if(busy)return;
     if(!available()){permissions();return;}
     if(reviewing){trash();return;}
     if(!chosen.isEmpty()){reviewing=true;render();list.setSelection(0);}
   });flex(foot,action);root.addView(foot);show(home);setContentView(frame);
 }
 boolean has(String p){return checkSelfPermission(p)==0;}
 boolean partial(){return Build.VERSION.SDK_INT>=34 && has(READ_MEDIA_VISUAL_USER_SELECTED);}
 boolean can(boolean video){return Build.VERSION.SDK_INT<33?has(READ_EXTERNAL_STORAGE):has(video?READ_MEDIA_VIDEO:READ_MEDIA_IMAGES);}
 boolean available(){return can(true)||can(false)||partial();}
 void permissions(){
   if(can(true)&&can(false)){settings();return;}
   String[] p=Build.VERSION.SDK_INT>=34?new String[]{READ_MEDIA_VIDEO,READ_MEDIA_IMAGES,READ_MEDIA_VISUAL_USER_SELECTED}:
     Build.VERSION.SDK_INT>=33?new String[]{READ_MEDIA_IMAGES,READ_MEDIA_VIDEO}:new String[]{READ_EXTERNAL_STORAGE};
   requestPermissions(p,1);
 }
 void settings(){startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){
   super.onRequestPermissionsResult(r,p,g);
   if(!available())new AlertDialog.Builder(this).setMessage("To see local photos and videos, allow media access under Permissions.").setPositiveButton("Settings",(d,i)->settings()).setNegativeButton("Close",null).show();
 }
 protected void onResume(){super.onResume();if(rounds==null)scan();else if(!available()){reset();scan();}}
 protected void onDestroy(){gen++;worker.shutdownNow();thumbs.shutdownNow();super.onDestroy();}
 void scan(){
   final int ticket=++gen;
   boolean vid=can(true)||partial(),pic=can(false)||partial();
   busy=vid||pic;all.clear();if(!busy){chosen.clear();reviewing=false;}render();
   if(!busy)return;
   worker.execute(()->{
     ArrayList<Item> found=new ArrayList<>();
     try{
       if(vid)read(found,true,ticket);
       if(pic)read(found,false,ticket);
       found.sort((a,b)->Long.compare(b.bytes,a.bytes));
       runOnUiThread(()->{
         if(gen!=ticket)return;
         all=found;busy=false;
         HashSet<Uri> ids=new HashSet<>();for(Item x:all)ids.add(x.uri);
         chosen.retainAll(ids);if(chosen.isEmpty())reviewing=false;render();
       });
     }catch(Exception e){runOnUiThread(()->{if(gen==ticket){busy=false;chosen.clear();reviewing=false;render();status.setText("Scan failed. Check media access and reopen.");}});}
   });
 }
 void read(ArrayList<Item> dst,boolean video,int ticket){
   Uri base=video?MediaStore.Video.Media.getContentUri("external_primary"):MediaStore.Images.Media.getContentUri("external_primary");
   String[] cols={"_id","_display_name","relative_path","_size","mime_type","datetaken","date_added","duration"};
   try(Cursor c=getContentResolver().query(base,video?cols:Arrays.copyOf(cols,7),"is_trashed=0 AND is_pending=0",null,null)){
     if(c==null)throw new IllegalStateException();
     while(gen==ticket&&c.moveToNext()&&!Thread.currentThread().isInterrupted()){
       Item x=new Item();x.uri=ContentUris.withAppendedId(base,c.getLong(0));x.name=c.getString(1);
       x.path=c.isNull(2)?"":c.getString(2);x.bytes=c.getLong(3);x.mime=c.getString(4);x.video=video;
       x.time=c.getLong(5);if(x.time<=0)x.time=c.getLong(6)*1000;
       if(video)x.seconds=c.getLong(7)/1000;dst.add(x);
     }
   }
 }
 void render(){
   shown.clear();long total=0,selected=0;
   for(Item x:all){
     boolean picked=chosen.contains(x.uri);if(picked)selected+=x.bytes;
     if(reviewing?picked:match(filter,x.video,x.path+x.name)){shown.add(x);total+=x.bytes;}
   }
   boolean ok=available();
   headline.setText(!ok?"Find large files":reviewing?"Review selection":size(Environment.getDataDirectory().getUsableSpace())+" free");
   sub.setText(!ok?"Review photos and videos on this phone, largest first. Scanning stays on your device.":reviewing?"Trash can still use storage until emptied. Check your backups before removing files.":(can(true)&&can(false)?"Internal storage":"Limited media access")+"  ·  Tap to preview. + selects. Leaving clears your session.");
   play.setVisibility(ok&&!reviewing&&!busy&&!all.isEmpty()?0:8); filters.setVisibility(ok&&!reviewing?0:8);
   for(int i=0;i<4;i++){tabs[i].setBackground(bg(i==filter?CARD:BG));tabs[i].setTextColor(i==filter?MINT:MUTE);}
   status.setText(!ok?"No changes without your approval.":busy?"Reading media…":shown.size()+" files   ·   "+size(total)+"   ·   Largest first");
   clear.setText(reviewing?"Back":"Clear");clear.setVisibility(chosen.isEmpty()?8:0);
   action.setText(!ok?"Choose media access":busy?"Scanning…":chosen.isEmpty()?"Select files to review":(reviewing?"Move to Trash":"Review")+"  ·  "+chosen.size()+"  ·  "+size(selected));
   boolean enabled=!busy&&(!ok||!chosen.isEmpty());action.setEnabled(enabled);
   action.setBackground(bg(enabled?(reviewing?0xffffba9d:MINT):CARD));action.setTextColor(enabled?BG:MUTE);rows.notifyDataSetChanged();
 }
 void trash(){
   if(shown.isEmpty()||shown.size()!=chosen.size())return;
   ArrayList<Uri> ids=new ArrayList<>();for(Item x:shown)ids.add(x.uri);
   try{startIntentSenderForResult(MediaStore.createTrashRequest(getContentResolver(),ids,true).getIntentSender(),2,null,0,0,0);}
   catch(Exception e){note("Unable to open Android Trash. Refresh and try again.");}
 }
 protected void onActivityResult(int r,int result,Intent data){
   super.onActivityResult(r,result,data);
   if(r==2&&result==RESULT_OK){chosen.clear();reviewing=false;note("Trash request approved. Check your gallery’s Trash before emptying it.");}
 }
 public void onBackPressed(){if(rounds!=null){rounds.back();return;}if(reviewing){reviewing=false;render();}else super.onBackPressed();}
 void note(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 void image(Item x,ImageView img,int side){
   CancellationSignal signal=new CancellationSignal();
   img.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
     public void onViewAttachedToWindow(View v){}
     public void onViewDetachedFromWindow(View v){signal.cancel();img.setImageDrawable(null);}
   });
   thumbs.execute(()->{try{
     if(signal.isCanceled())return;
     Bitmap bmp=getContentResolver().loadThumbnail(x.uri,new Size(side,side),signal);
     runOnUiThread(()->{if(!signal.isCanceled())img.setImageBitmap(bmp);});
   }catch(Exception ignored){runOnUiThread(()->{if(!signal.isCanceled())img.setImageResource(android.R.drawable.ic_menu_report_image);});}});
 }
 void preview(Item x){
   Dialog d=preview=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
   d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
   LinearLayout l=box(false);l.setPadding(dp(16),dp(42),dp(16),dp(42));
   l.addView(label(x.name+"  ·  "+size(x.bytes),16,WHITE));
   l.addView(label(x.path,14,MUTE));
   if(x.video){
     VideoView video=new VideoView(this);FrameLayout area=new FrameLayout(this);
     area.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));flex(l,area);
     video.setVideoURI(x.uri);video.setOnErrorListener((m,a,b)->{note("Cannot play this video");return true;});
     video.setOnPreparedListener(m->video.seekTo(1));
     l.addView(button("Play / pause",v->{if(video.isPlaying())video.pause();else video.start();}));
     d.setOnDismissListener(v->{video.stopPlayback();preview=null;});
   }else{ImageView img=new ImageView(this);flex(l,img);image(x,img,1440);d.setOnDismissListener(v->preview=null);}
   l.addView(button("Done",v->d.dismiss()));d.setContentView(l);d.show();
 }
 class Rows extends BaseAdapter {
   public int getCount(){return shown.size();}
   public Item getItem(int i){return shown.get(i);}
   public long getItemId(int i){return i;}
   public View getView(int i,View old,ViewGroup parent){
     Item x=getItem(i);boolean picked=chosen.contains(x.uri);
     LinearLayout row=box(true);row.setPadding(dp(8),dp(9),0,dp(9));row.setBackground(bg(picked?0xff204842:CARD));
     ImageView img=new ImageView(Main.this);img.setScaleType(ImageView.ScaleType.CENTER_CROP);img.setBackground(bg(BG));
     row.addView(img,dp(62),dp(62));
     row.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
       CancellationSignal signal;
       public void onViewAttachedToWindow(View v){
         if(thumbs.isShutdown())return;
         CancellationSignal s=signal=new CancellationSignal();
         thumbs.execute(()->{try{
           if(s.isCanceled())return;
           Bitmap bmp=getContentResolver().loadThumbnail(x.uri,new Size(180,180),s);
           runOnUiThread(()->{if(!s.isCanceled())img.setImageBitmap(bmp);});
         }catch(Exception ignored){}});
       }
       public void onViewDetachedFromWindow(View v){if(signal!=null)signal.cancel();img.setImageDrawable(null);}
     });
     LinearLayout desc=box(false);desc.setPadding(dp(10),0,0,0);
     desc.addView(label(size(x.bytes)+(x.video?String.format(Locale.US,"  ·  ▶ %d:%02d",x.seconds/60,x.seconds%60):"  ·  Photo"),15,MINT));
     TextView name=label(x.name,14,WHITE);if(!reviewing){name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);}
     desc.addView(name);desc.addView(label(x.path,12,MUTE));flex(row,desc);
     row.setOnClickListener(v->preview(x));
     TextView pick=button(picked?"✓":"+",v->{
       if(!chosen.remove(x.uri)){if(chosen.size()>=100){note("Review up to 100 files at a time.");return;}chosen.add(x.uri);}
       if(chosen.isEmpty())reviewing=false;render();
     });
     pick.setContentDescription((picked?"Deselect ":"Select ")+x.name);pick.setTextSize(23);pick.setMinWidth(dp(50));row.addView(pick);return row;
   }
 }
}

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
import static app.nazar.media.preview.Decisions.*;
import static android.Manifest.permission.*;
import static app.nazar.media.preview.Logic.*;

public class Main extends Activity {
 static int BG=0xff0e191f,CARD=0xff1c3038,MINT=0xff86ead0,WHITE=0xfff3f8fa,MUTE=0xffaec3ca;
 static class Item {
   Uri uri; String name,path,mime; boolean video,favorite; int width,height; String key; long bytes,seconds,time;
 }
 ArrayList<Item> all=new ArrayList<>(), shown=new ArrayList<>();
 HashSet<Uri> chosen=new HashSet<>();
 ExecutorService worker=Executors.newSingleThreadExecutor(),thumbs=Executors.newFixedThreadPool(2);

 final Decisions<Item> plan=new Decisions<>();
 final LinkedHashSet<Item> selected=new LinkedHashSet<>();
 final HashSet<String> keeps=new HashSet<>(),pins=new HashSet<>();
 final LinkedHashSet<String> recent=new LinkedHashSet<>();
 SharedPreferences prefs;
 boolean showStats=true;
 boolean remember,saveStyle,saveFolders,left,grid,haptics=true,sound,busy,external,loaded;
 int theme,filter,thumb=84,sensitivity=68,page;
 volatile int gen;
 String folder="";
 FrameLayout frame;
 LinearLayout shell,nav;
 GridView list;
 Rounds rounds;
 Dialog preview;
 Viewer viewer;
 Review review;
 Tutorial tutorial;
 TextView storageText;
 ProgressBar storageBar;
 int access=-1;
 boolean refreshAccess,questsAfterAccess;
 int grants(){return (can(true)?1:0)|(can(false)?2:0)|(partial()?4:0);}
 void storage(){
   if(storageText==null)return;
   java.io.File volume=Environment.getDataDirectory();
   long free=volume.getUsableSpace(),total=volume.getTotalSpace();
   if(total<=0){storageText.setText("Storage unavailable");storageBar.setVisibility(8);return;}
   double pct=100d*free/total;
   String status=pct<10?"Very low":pct<20?"Low":"Available";
   storageText.setText(String.format(Locale.getDefault(),"%.1f / %.1f GB free\n%.1f%%  ·  %s",free/1e9,total/1e9,pct,status));
   storageBar.setVisibility(0);
   storageBar.setProgress((int)Math.round(pct*10));
   storageBar.setProgressTintList(android.content.res.ColorStateList.valueOf(pct<10?0xffe85347:pct<20?0xffdf9516:MINT));
 }
 void show(View v){frame.removeAllViews();frame.addView(v);}
 void reset(){
   gen++;tutorial=null;if(preview!=null)preview.dismiss();
   if(rounds!=null)rounds.close();
   all.clear();shown.clear();chosen.clear();plan.clear();selected.clear();review=null;
   loaded=false;busy=false;folder="";filter=0;frame.removeAllViews();list=null;
   restore();
 }
 protected void onPause(){
   if(viewer!=null)viewer.pauseForSwitch();
   super.onPause();
 }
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
 void swipeButton(TextView button,int action){
   boolean light=BG==0xfff4faf8;
   int tint=(light?new int[]{0xff00604b,0xffa4212c,0xff805100,0xff254e9c}
                  :new int[]{0xff86ead0,0xffffa69d,0xffffd66e,0xffafceff})[action];
   int edge=dp(32);
   Bitmap icon=Bitmap.createBitmap(edge,edge,Bitmap.Config.ARGB_8888);
   Canvas c=new Canvas(icon);c.scale(edge/32f,edge/32f);
   c.rotate(new int[]{0,180,-90,90}[action],16,16);
   Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);brush.setColor(tint);
   brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(3.6f);
   brush.setStrokeCap(Paint.Cap.ROUND);brush.setStrokeJoin(Paint.Join.ROUND);
   Path arrow=new Path();arrow.moveTo(4,16);arrow.lineTo(28,16);
   arrow.moveTo(18,6);arrow.lineTo(28,16);arrow.lineTo(18,26);c.drawPath(arrow,brush);
   android.graphics.drawable.BitmapDrawable drawable=new android.graphics.drawable.BitmapDrawable(getResources(),icon);
   drawable.setBounds(0,0,edge,edge);button.setCompoundDrawables(null,drawable,null,null);
   button.setCompoundDrawablePadding(dp(2));button.setMinHeight(dp(66));button.setPadding(0,dp(5),0,dp(5));
   button.setTextColor(WHITE);button.setTypeface(Typeface.DEFAULT_BOLD);button.setBackground(bg(CARD));
   button.setContentDescription(button.getText()+", swipe "+new String[]{"right","left","up","down"}[action]);
 }
 public void onCreate(Bundle b){
   super.onCreate(b);
   getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

   prefs=getSharedPreferences("options",MODE_PRIVATE);
   shell=box(false);frame=new FrameLayout(this);nav=box(true);flex(shell,frame);shell.addView(nav);
   getWindow().setDecorFitsSystemWindows(false);
   shell.setOnApplyWindowInsetsListener((v,w)->{
     Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
     v.setPadding(i.left+dp(12),i.top+dp(4),i.right+dp(12),i.bottom+dp(4));return w;});
   setContentView(shell);
   shell.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
     public void onViewAttachedToWindow(View v){applyBars();}
     public void onViewDetachedFromWindow(View v){}
   });
   restore();
 }
  boolean has(String p){return checkSelfPermission(p)==0;}
 boolean partial(){return Build.VERSION.SDK_INT>=34 && has(READ_MEDIA_VISUAL_USER_SELECTED);}
 boolean can(boolean video){return Build.VERSION.SDK_INT<33?has(READ_EXTERNAL_STORAGE):has(video?READ_MEDIA_VIDEO:READ_MEDIA_IMAGES);}
 boolean available(){return can(true)||can(false)||partial();}
 void permissions(){
   if(can(true)&&can(false)){settings();return;}
   String[] p=Build.VERSION.SDK_INT>=34?new String[]{READ_MEDIA_VIDEO,READ_MEDIA_IMAGES,READ_MEDIA_VISUAL_USER_SELECTED}:
     Build.VERSION.SDK_INT>=33?new String[]{READ_MEDIA_IMAGES,READ_MEDIA_VIDEO}:new String[]{READ_EXTERNAL_STORAGE};
   refreshAccess=true;requestPermissions(p,1);
 }
 void settings(){refreshAccess=true;startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){
   super.onRequestPermissionsResult(r,p,g);
   if(!available())new AlertDialog.Builder(this).setMessage("To see local photos and videos, allow media access under Permissions.").setPositiveButton("Settings",(d,i)->settings()).setNegativeButton("Close",null).show();
 }
 protected void onResume(){
   super.onResume();
   if(external)return;
   int now=grants();
   if(access!=now||refreshAccess){
     if(access!=-1){reset();nav.setVisibility(View.VISIBLE);nav.setEnabled(true);}
     access=now;refreshAccess=false;if(now==0)questsAfterAccess=false;scan();
   }else storage();
 }
 protected void onDestroy(){gen++;worker.shutdownNow();thumbs.shutdownNow();super.onDestroy();}
 void scan(){
   final int ticket=++gen;
   boolean vid=can(true)||partial(),pic=can(false)||partial();
   busy=vid||pic;all.clear();loaded=busy;library();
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
         if(questsAfterAccess){questsAfterAccess=false;if(page==0&&tutorial==null){navigate(1);return;}}
         if(tutorial!=null&&tutorial.completed)tutorial.offerQuests();
         else if(page==0&&tutorial==null)library();
         else if(page==1&&rounds!=null&&rounds.mode==-1)rounds.menu();
       });
     }catch(Exception e){runOnUiThread(()->{if(gen==ticket){busy=false;loaded=false;questsAfterAccess=false;navigate(0);note("Scan failed. Check access and reopen.");}});}
   });
 }
  void read(ArrayList<Item> dst,boolean video,int ticket){
   Uri base=video?MediaStore.Video.Media.getContentUri("external_primary"):MediaStore.Images.Media.getContentUri("external_primary");
   String[] cols={"_id","_display_name","relative_path","_size","mime_type","datetaken","date_added","is_favorite","width","height","generation_added","duration"};
   try(Cursor c=getContentResolver().query(base,video?cols:Arrays.copyOf(cols,11),"is_trashed=0 AND is_pending=0",null,null)){
     if(c==null)throw new IllegalStateException();
     while(gen==ticket&&c.moveToNext()&&!Thread.currentThread().isInterrupted()){
       Item x=new Item();x.uri=ContentUris.withAppendedId(base,c.getLong(0));x.name=c.getString(1);
       x.path=c.isNull(2)?"":c.getString(2);x.bytes=c.getLong(3);x.mime=c.getString(4);x.video=video;
       x.time=c.getLong(5);if(x.time<=0)x.time=c.getLong(6)*1000;
       x.favorite=c.getInt(7)!=0;x.width=c.getInt(8);x.height=c.getInt(9);
       x.key=(video?"v":"p")+c.getLong(0)+"-"+c.getLong(10);
       if(video)x.seconds=c.getLong(11)/1000;dst.add(x);
     }
   }
 }
 void note(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 TextView photoStats(Item x,Item other){
   long pixels=(long)x.width*x.height,peer=(long)other.width*other.height;
   boolean higher=peer>0&&pixels>peer;
   String dim=pixels>0?x.width+" × "+x.height+"\n"+String.format(Locale.getDefault(),"%.2f MP",pixels/1e6):"Dimensions unavailable";
   TextView t=label(dim+"  ·  "+size(x.bytes)+(higher?"\nHigher resolution":""),12,higher?MINT:MUTE);
   t.setMinLines(3);t.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);if(higher)t.setTypeface(Typeface.DEFAULT_BOLD);
   t.setVisibility(showStats?0:8);return t;
 }
 TextView statsButton(Runnable update){
   TextView b=btn(showStats?"Hide details":"Show details",()->{showStats=!showStats;persist();update.run();});
   b.setPadding(dp(2),0,dp(2),0);return b;
 }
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
 void restore(){
   remember=prefs.getBoolean("keep",false);saveStyle=prefs.getBoolean("style",false);saveFolders=prefs.getBoolean("folders",false);
   keeps.clear();pins.clear();recent.clear();
   if(remember)keeps.addAll(prefs.getStringSet("ids",Collections.emptySet()));
   if(saveFolders){pins.addAll(prefs.getStringSet("pins",Collections.emptySet()));for(int i=0;i<5;i++){String p=prefs.getString("r"+i,"");if(!p.isEmpty())recent.add(p);}}
   showStats=prefs.getBoolean("stats",true);
   theme=prefs.getInt("theme",0);thumb=prefs.getInt("thumb",84);sensitivity=prefs.getInt("gesture",68);
   left=prefs.getBoolean("left",false);grid=prefs.getBoolean("grid",false);haptics=prefs.getBoolean("haptic",true);sound=prefs.getBoolean("sound",false);
   colors();
 }
 void persist(){
   SharedPreferences.Editor e=prefs.edit().clear();
   if(remember)e.putBoolean("keep",true).putStringSet("ids",new HashSet<>(keeps));
   if(saveFolders){
     e.putBoolean("folders",true).putStringSet("pins",new HashSet<>(pins));int i=0;
     for(String p:recent){e.putString("r"+i++,p);if(i==5)break;}
   }
   if(saveStyle)e.putBoolean("style",true).putBoolean("stats",showStats).putInt("theme",theme).putInt("thumb",thumb).putInt("gesture",sensitivity)
       .putBoolean("left",left).putBoolean("grid",grid).putBoolean("haptic",haptics).putBoolean("sound",sound);
   e.apply();
 }
 void colors(){
   boolean light=theme==1||theme==0&&(getResources().getConfiguration().uiMode&48)==16;
   BG=light?0xfff4faf8:theme==3?Color.BLACK:0xff0e191f;
   WHITE=light?0xff142628:0xfff3f8fa;MUTE=light?0xff42595e:0xffaec3ca;
   MINT=light?0xff006750:0xff86ead0;CARD=light?0xffddeee9:theme==3?0xff121212:0xff1c3038;
   shell.setBackgroundColor(BG);
   if(shell.isAttachedToWindow())applyBars();
 }
 void applyBars(){
   WindowInsetsController controller=shell.getWindowInsetsController();
   if(controller==null)return;
   int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
       |WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
   controller.setSystemBarsAppearance(BG==0xfff4faf8?mask:0,mask);
 }
 public void onConfigurationChanged(android.content.res.Configuration config){
   super.onConfigurationChanged(config);if(viewer!=null)viewer.rotate(config.orientation);if(theme==0&&tutorial==null&&rounds==null&&review==null&&preview==null){colors();if(page==3)options();else library();}
 }
 TextView btn(String t,Runnable r){return button(t,v->r.run());}
 TextView primary(String t,Runnable r){TextView b=btn(t,r);b.setBackground(bg(MINT));b.setTextColor(BG);return b;}
 LinearLayout strip(LinearLayout l){HorizontalScrollView s=new HorizontalScrollView(this);LinearLayout b=box(true);s.addView(b);l.addView(s);return b;}
 LinearLayout scroll(LinearLayout l){ScrollView s=new ScrollView(this);LinearLayout b=box(false);s.addView(b);flex(l,s);return b;}
 void navigate(int i){
   tutorial=null;
   if(external)return;
   if(rounds!=null)rounds.close();
   review=null;selected.clear();
   if(i==0)library();
   if(i==1){tabs(1);rounds=new Rounds(this);rounds.menu();}
   if(i==2){tabs(2);review=new Review(this);review.show();}
   if(i==3)options();
 }
 void tabs(int i){
   page=i;nav.removeAllViews();String[] t={"Library","Quests","Review","Settings"};
   for(int k=0;k<4;k++){int j=k;TextView b=btn(t[j],()->navigate(j));b.setTextSize(13);b.setPadding(0,0,0,0);if(j==i)b.setBackground(bg(CARD));flex(nav,b);}
 }

 void end(){navigate(2);}
 public void onBackPressed(){
   if(external)return;
   if(tutorial!=null){tutorial.back();return;}
   if(review!=null&&review.finished){review.quit();return;}
   if(rounds!=null){rounds.back();return;}
   if(page!=0||!selected.isEmpty()){navigate(0);return;}
   end();
 }
 void toggle(LinearLayout l,String t,boolean state,java.util.function.Consumer<Boolean> change){
   Switch s=new Switch(this);s.setText(t);s.setTextColor(WHITE);s.setChecked(state);s.setMinHeight(dp(48));
   s.setOnCheckedChangeListener((v,b)->{change.accept(b);persist();});l.addView(s);
 }
 void options(){
   tabs(3);LinearLayout root=box(false);root.addView(label("Settings",26,WHITE));LinearLayout l=scroll(root);show(root);
   l.addView(label("Appearance",16,MINT));LinearLayout themes=strip(l);
   String[] t={"System","Light","Dark","AMOLED"};
   for(int i=0;i<4;i++){int n=i;themes.addView(btn((i==theme?"✓ ":"")+t[i],()->{theme=n;colors();persist();options();}));}
   toggle(l,"Show photo comparison details",showStats,b->showStats=b);
   toggle(l,"Grid view",grid,b->grid=b);toggle(l,"Left-handed controls",left,b->left=b);
   toggle(l,"Haptics",haptics,b->haptics=b);toggle(l,"Quest sounds",sound,b->sound=b);
   l.addView(btn("Thumbnail size  ·  "+thumb+" dp",()->{thumb=thumb==84?126:thumb==126?60:84;persist();options();}));
   l.addView(btn("Swipe distance  ·  "+sensitivity+" dp",()->{sensitivity=sensitivity==68?96:sensitivity==96?42:68;persist();options();}));
   l.addView(label("Privacy",20,MINT));
   l.addView(label("Photos and videos stay on your device. No uploads or tracking.",15,WHITE));
   l.addView(label("Switch apps and return through Recents. Your screen is hidden there. Pending choices stay in memory until you finish, change access or Android closes the app.",14,MUTE));
   l.addView(label("Remember on this device",17,MINT));
   l.addView(label("All three switches start off. Turn one on to save that information between sessions. Turning it off erases the saved information. Changes already made to your gallery remain.",14,MUTE));
   toggle(l,"Confirmed Keeps (file IDs only)",remember,b->{remember=b;if(!b)keeps.clear();});
   toggle(l,"Appearance and controls",saveStyle,b->saveStyle=b);
   toggle(l,"Remember folder shortcuts",saveFolders,b->{saveFolders=b;if(!b){pins.clear();recent.clear();}});
   l.addView(label("Keeps pinned folders and up to five recent Move or Copy destinations on this phone. Turn it off to forget the shortcuts. Your folders and files stay where they are.",14,MUTE));
   l.addView(btn("Turn all off and erase saved preferences",()->new AlertDialog.Builder(this).setMessage("Remove saved Keeps, folder paths and settings? Pending choices and gallery files stay unchanged.").setPositiveButton("Erase",(d,i)->{remember=saveStyle=saveFolders=false;keeps.clear();pins.clear();recent.clear();persist();options();}).setNegativeButton("Cancel",null).show()));
   l.addView(btn("Forget all decisions",()->new AlertDialog.Builder(this).setMessage("Clear saved Keep IDs and all pending choices? Gallery changes remain.").setPositiveButton("Forget",(d,i)->{keeps.clear();plan.clear();chosen.clear();persist();options();}).setNegativeButton("Cancel",null).show()));
   l.addView(btn("Media access",this::permissions));l.addView(btn("Replay First Steps",()->new Tutorial(this).start()));
   l.addView(label("Finishing or dismissing First Steps saves one local setting to hide the prompt. Practice choices are never saved.",14,MUTE));
 }
 boolean locked(Item x){return x.favorite||keeps.contains(x.key)||plan.protectedItem(x);}
 boolean decide(Collection<Item> items,int kind,String path){
   if(items.isEmpty())return false;
   for(Item x:items){
     if(plan.protectedItem(x)&&kind>=0&&kind!=plan.kind(x)&&kind!=STAR){note("Clear the previous protection decision before replacing it.");return false;}
     if(kind==TRASH&&locked(x)){note("Remove protection first. Gallery favorites stay protected.");return false;}
     if(kind==STAR&&x.favorite){note("Already a gallery favorite");return false;}
   }
   plan.change(items,kind,path);sync();return true;
 }
 void sync(){
   chosen.clear();for(Item x:plan.entries.keySet())if(plan.kind(x)==TRASH)chosen.add(x.uri);
 }
 void undo(){plan.undo();sync();}
 void refresh(){selected.clear();if(review!=null)review.show();else library();}
 void choices(List<Item> items){
   String[] labels={"Keep","Discard for review","Favorite in gallery","Later","Move to folder","Copy to folder","Clear pending choice","Remove saved Keep"};
   new AlertDialog.Builder(this).setTitle(items.size()+" selected · replaces pending choice").setItems(labels,(d,i)->{
     if(i==MOVE||i==COPY){Folders.pick(this,items,p->{if(decide(items,i,p))refresh();});return;}
     if(i==7){new AlertDialog.Builder(this).setMessage("Remove saved Keep for these files? Gallery favorites remain protected.").setPositiveButton("Remove",(z,j)->{for(Item x:items)keeps.remove(x.key);persist();refresh();}).setNegativeButton("Cancel",null).show();return;}
     if(decide(items,i==6?-1:i,""))refresh();
   }).show();
 }
 void hidePractice(){getSharedPreferences("onboarding",MODE_PRIVATE).edit().putBoolean("hidden",true).apply();}
 boolean showPractice(){return !getSharedPreferences("onboarding",MODE_PRIVATE).getBoolean("hidden",false);}
 void library(){
   tabs(0);LinearLayout l=box(false);show(l);
   LinearLayout head=box(true),meter=box(false);flex(head,meter);
   storageText=label("",15,WHITE);storageText.setGravity(Gravity.CENTER);meter.addView(storageText);
   storageBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
   storageBar.setMax(1000);meter.addView(storageBar,-1,dp(12));storage();
   head.addView(btn("Undo",()->{undo();refresh();}));head.addView(btn("End",this::end));l.addView(head);
   if(showPractice()){
     LinearLayout prompt=box(true);l.addView(prompt);
     flex(prompt,btn("First Steps  ·  Try 3 photos",()->new Tutorial(this).start()));
     TextView close=btn("×",()->{hidePractice();prompt.setVisibility(View.GONE);});
     close.setTextSize(24);close.setContentDescription("Dismiss First Steps");prompt.addView(close,dp(48),dp(48));
   }
   if(!available()){l.addView(label("Allow access to browse local media. Practice is available in Settings.",16,MUTE));l.addView(primary("Choose media access",this::permissions));return;}
   if(busy){l.addView(label("Reading media…",16,MUTE));return;}
   LinearLayout bar=strip(l);bar.setGravity(Gravity.CENTER);
   ((HorizontalScrollView)bar.getParent()).setFillViewport(true);
   String[] names={"All","Videos","Photos","Screenshots","Protected"};
   for(int i=0;i<names.length;i++){int j=i;TextView tab=btn(names[i],()->{filter=j;selected.clear();library();});
     tab.setTextSize(13);tab.setPadding(dp(6),0,dp(6),0);tab.setMinWidth(dp(48));
     if(filter==i){tab.setSelected(true);tab.setBackground(bg(CARD));tab.setTypeface(Typeface.DEFAULT_BOLD);}
     bar.addView(tab);}
   LinearLayout tools=box(true);l.addView(tools);
   flex(tools,btn(folder.isEmpty()?"All folders ▾":folder,()->{
     TreeSet<String> paths=new TreeSet<>();for(Item x:all)paths.add(x.path);
     ArrayList<String> dirs=new ArrayList<>(paths);dirs.add(0,"All folders");
     new AlertDialog.Builder(this).setItems(dirs.toArray(new String[0]),(d,i)->{folder=i==0?"":dirs.get(i);selected.clear();library();}).show();
   }));
   tools.addView(btn("Create folder",()->Folders.create(this)));
   tools.addView(btn(grid?"List":"Grid",()->{grid=!grid;persist();library();}));
   shown.clear();for(Item x:all)if((folder.isEmpty()||folder.equals(x.path))&&(filter==4?locked(x):match(filter,x.video,x.path+x.name)))shown.add(x);
   l.addView(label(shown.size()+" files  ·  "+(can(true)&&can(false)?"Largest first":"Limited access")+"  ·  Hold to select",13,MUTE));
   list=new GridView(this);list.setNumColumns(grid?GridView.AUTO_FIT:1);list.setColumnWidth(dp(thumb+36));list.setVerticalSpacing(dp(6));list.setHorizontalSpacing(dp(6));
   list.setAdapter(new Rows());flex(l,list);
   LinearLayout foot=box(true);l.addView(foot);
   TextView action=primary("",()->{if(selected.isEmpty())end();else choices(new ArrayList<>(selected));});
   Runnable update=()->{
     long n=0;for(Item x:selected)n+=x.bytes;
     action.setText(selected.isEmpty()?"Review  ·  "+plan.entries.size():"Actions  ·  "+selected.size()+"  ·  "+size(n));
     ((BaseAdapter)list.getAdapter()).notifyDataSetChanged();
   };
   flex(foot,action);foot.addView(btn("Clear",()->{selected.clear();update.run();}));update.run();
   list.setOnItemClickListener((p,v,i,id)->{Item x=shown.get(i);if(selected.isEmpty())preview(x);else{if(!selected.remove(x))selected.add(x);update.run();}});
   list.setOnItemLongClickListener((p,v,i,id)->{selected.add(shown.get(i));drag=true;update.run();return true;});
   list.setOnTouchListener((v,e)->{
     if(e.getAction()==0)drag=false;
     if(!drag)return false;
     if(e.getAction()==2){int i=list.pointToPosition((int)e.getX(),(int)e.getY());if(i>=0&&i<shown.size()&&selected.add(shown.get(i)))update.run();}
     if(e.getAction()==1||e.getAction()==3)drag=false;
     return false;
   });
 }
 boolean drag;
 void preview(Item x){new Viewer(this).open(x,null);}
 class Rows extends BaseAdapter {
   public int getCount(){return shown.size();}
   public Item getItem(int i){return shown.get(i);}
   public long getItemId(int i){return i;}
   public View getView(int i,View old,ViewGroup parent){
     Item x=getItem(i);LinearLayout row=box(!grid);row.setBackground(bg(CARD));row.setPadding(dp(5),dp(5),dp(5),dp(5));
     ImageView img=new ImageView(Main.this);img.setScaleType(ImageView.ScaleType.CENTER_CROP);
     row.addView(img,grid?-1:dp(thumb),dp(thumb));image(x,img,thumb*3);
     LinearLayout desc=box(false);desc.setPadding(dp(5),0,0,0);
     String prefix=(selected.contains(x)?"◉ ":selected.isEmpty()?"":"○ ")+(locked(x)?"◆ ":"")+(x.video?"▶ ":"");
     desc.addView(label(prefix+size(x.bytes),14,MINT));
     TextView name=label(x.name,13,WHITE);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);desc.addView(name);
     if(!grid)desc.addView(label(x.path,12,MUTE));
     if(plan.kind(x)>=0)desc.addView(label(plan.entries.get(x).toString(),12,MINT));
     if(grid)row.addView(desc);else flex(row,desc);
     return row;
   }
 }
 protected void onActivityResult(int code,int result,Intent data){
   super.onActivityResult(code,result,data);if(review!=null)review.result(code,result==RESULT_OK);
 }
}

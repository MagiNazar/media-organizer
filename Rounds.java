package app.nazar.media.preview;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.net.Uri;
import android.app.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.Future;
import java.io.*;
import static app.nazar.media.preview.Main.*;
import static app.nazar.media.preview.Logic.*;

class Rounds {
 final Main a;
 final Handler timer=new Handler(Looper.getMainLooper());
 final ArrayList<Item> deck=new ArrayList<>();
 final ArrayList<Integer> moves=new ArrayList<>();
 final HashSet<Uri> initial=new HashSet<>();
 final String[] names={"Keep","Discard","Favorite","Later"};
 LinearLayout panel;
 TextView clock;
 ProgressBar meter;
 String title;
 int mode=-1,leader,errors;
 long deadline;
 boolean summary,sound=false,haptics=true;
 Future<?> job;
 int dp(int v){return a.dp(v);}
 Rounds(Main a){this.a=a;sound=a.sound;haptics=a.haptics;}
 TextView text(String s,int sp,int color){
   TextView t=a.label(s,sp,color);t.setPadding(0,dp(4),0,dp(4));return t;
 }
 TextView btn(String s,Runnable r){
   TextView t=a.button(s,v->r.run());t.setSoundEffectsEnabled(false);return t;
 }
 void stop(){if(pending!=null){pending.cancel();pending=null;}timer.removeCallbacksAndMessages(null);if(job!=null)job.cancel(true);job=null;}
 void close(){stop();a.rounds=null;}
 void exit(boolean review){
   a.navigate(review?2:0);
 }
 void back(){
   if(mode<0)exit(false);
   else if(summary||job!=null||moves.isEmpty())menu();
   else finish();
 }
 void base(String name){
   panel=a.box(false);LinearLayout top=a.box(true);
   top.addView(btn("‹  Back",this::back));a.flex(top,text(name,18,WHITE));
   top.addView(btn("End",a::end));
   panel.addView(top);a.show(panel);
 }
 LinearLayout scroll(){
   ScrollView sc=new ScrollView(a);LinearLayout l=a.box(false);sc.addView(l);a.flex(panel,sc);return l;
 }
 void option(LinearLayout l,String name,String info,int id){
   LinearLayout card=a.box(false);card.setBackground(a.bg(CARD));card.setPadding(dp(14),dp(6),dp(14),dp(6));
   TextView heading=text(name,17,MINT);heading.setTypeface(Typeface.DEFAULT_BOLD);
   card.addView(heading);card.addView(text(info,14,WHITE));card.setFocusable(true);
   card.setOnClickListener(v->{if(id==14)sortSetup();else start(id,name);});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(7);l.addView(card,p);
 }
 void menu(){
   stop();mode=-1;summary=false;deck.clear();moves.clear();initial.clear();originals.clear();deadline=0;
   base("Quests");LinearLayout l=scroll();
   l.addView(text("Pick a round. Tap End to review your choices before changing your gallery.",15,MUTE));
   if(a.busy||!a.available()){l.addView(btn("Go to library",()->a.navigate(0)));return;}
   l.addView(text("SORT AND CLEAN UP",12,MINT));
   option(l,"Sort It Out","Choose folders, then swipe photos into them. Review moves before they happen.",14);
   option(l,"Swipe review","Sort the files matching your current Library filters, one at a time.",12);
   option(l,"Heavy Hitters","Review your 10 largest videos first.",0);
   option(l,"Quick Draw","Sort shuffled photos and videos for two minutes.",1);
   option(l,"Screenshot Cemetery","Review up to 100 screenshots, largest first.",2);
   option(l,"The Purge","Review about 1 GB of your largest files. Keep as many as you like.",3);
   l.addView(text("COMPARE",12,MINT));
   option(l,"Lookalikes","Compare similar photos side by side. Keep both, discard either or both, or decide later.",13);
   option(l,"Déjà Vu","Find identical files and decide what to do with the extra copy.",4);
   option(l,"Best of the Bunch","Pick a winner from photos taken within 30 seconds. All photos stay.",11);
   option(l,"Then & Now","Compare your oldest and newest photos and review each one.",10);
   l.addView(text("REDISCOVER",12,MINT));
   option(l,"Memory Roulette","Revisit up to 20 random photos and videos.",5);
   option(l,"On This Day","See what you captured on this date in past years.",6);
   option(l,"Time Traveler","Review files from one randomly chosen month.",7);
   option(l,"Blast from the Past","Start with your 50 oldest photos and videos.",8);
   option(l,"Buried Treasures","Pick up to 20 random files from the oldest quarter of your library.",9);
   panel.addView(btn("Review session",a::end));
 }
 final String[] paths=new String[4];
 final String[] labels={"Right","Left","Up","Down"};
 void sortSetup(){
   mode=14;base("Sort It Out");LinearLayout l=scroll();
   l.addView(text("Give each swipe a job",20,WHITE));
   l.addView(text("Tap a direction to assign a folder. For example, swipe right to queue a move to Trips. Leave a direction on Later to set a photo aside for this session.",15,MUTE));
   boolean ready=false;
   for(int i=0;i<4;i++){
     int k=i;ready|=paths[i]!=null;
     LinearLayout row=a.box(true);row.setBackground(a.bg(CARD));
     TextView arrow=text(labels[i],14,WHITE);a.swipeButton(arrow,i);arrow.setGravity(Gravity.CENTER);
     row.addView(arrow,dp(80),-2);
     TextView choice=text(direction(i),15,MINT);choice.setPadding(dp(10),0,dp(6),0);a.flex(row,choice);
     row.addView(text("›",24,MUTE),dp(28),-2);row.setFocusable(true);
     row.setOnClickListener(v->{
       if(paths[k]==null)pickPath(k);
       else new AlertDialog.Builder(a).setTitle("Swipe "+labels[k].toLowerCase(Locale.ROOT))
         .setItems(new String[]{"Change folder","Set aside for later"},(d,j)->{
           if(j==0)pickPath(k);else{paths[k]=null;sortSetup();}
         }).show();
     });
     LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(6);l.addView(row,p);
   }
   l.addView(text("Photos only. Moves wait for confirmation in Review. Later leaves the original in place.",14,MUTE));
   TextView go=a.primary(ready?"Start sorting":"Choose at least one folder",()->start(14,"Sort It Out"));
   go.setEnabled(ready);go.setAlpha(ready?1:.55f);panel.addView(go);
 }
 void pickPath(int k){
   Folders.pick(a,Collections.singletonList(new Item()),path->{paths[k]=path;sortSetup();});
 }
 String direction(int i){return paths[i]==null?"Later":paths[i];}
 LocalDate date(Item x){return Instant.ofEpochMilli(x.time).atZone(ZoneId.systemDefault()).toLocalDate();}
 String stamp(Item x){return x.time>0?date(x).format(DateTimeFormatter.ofPattern("MMM d, yyyy")):"Undated";}
 void limit(int n){if(deck.size()>n)deck.subList(n,deck.size()).clear();}
 void start(int m,String name){
   mode=m;title=name;initial.addAll(a.chosen);leader=0;errors=0;
   LocalDate now=LocalDate.now();
   for(Item x:m==12?a.shown:a.all){
     if(initial.contains(x.uri)||m==14&&x.video)continue;
     if(m!=4&&m!=11&&m!=13&&(a.locked(x)||a.plan.kind(x)>=0))continue;
     if((m==4||m==13)&&a.plan.kind(x)>=0&&!a.plan.protectedItem(x))continue;
     if(m==13&&x.video||m==0&&!x.video||m==2&&!match(3,x.video,x.path+x.name))continue;
     if(m>=6&&m<=11&&x.time<=0||m==6&&!anniversary(date(x),now)||(m==10||m==11)&&x.video)continue;
     deck.add(x);
   }
   if(m>=8&&m<=11)deck.sort((x,y)->Long.compare(x.time,y.time));
   switch(m){
     case 0:limit(10);break;
     case 1:Collections.shuffle(deck);deadline=SystemClock.elapsedRealtime()+120000;break;
     case 2:limit(100);break;
     case 3:long sum=0;int count=0;for(Item x:deck){sum+=x.bytes;count++;if(sum>=1000000000L)break;}limit(count);break;
     case 4:duplicates();return;
     case 5:Collections.shuffle(deck);limit(20);break;
     case 7:if(!deck.isEmpty()){
       YearMonth month=YearMonth.from(date(deck.get(new Random().nextInt(deck.size()))));
       deck.removeIf(x->!month.equals(YearMonth.from(date(x))));title=month.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
     }break;
     case 8:limit(50);break;
     case 9:limit((deck.size()+3)/4);Collections.shuffle(deck);limit(20);break;
     case 10:if(deck.size()>1)deck.subList(1,deck.size()-1).clear();else deck.clear();break;
     case 11:burst();break;
     case 13:similar();return;
   }
   begin();
 }
 CancellationSignal pending;
 void similar(){
   base(title);
   TextView msg=text("Looking for similar photos on this device…",16,MUTE);
   panel.addView(msg);
   panel.addView(text("Up to 30 pairs, newest first. No photos leave your phone.",14,MUTE));
   panel.addView(btn("Cancel",this::menu));
   ArrayList<Item> input=new ArrayList<>(deck);deck.clear();
   CancellationSignal signal=pending=new CancellationSignal();
   job=a.worker.submit(()->{
     input.sort((x,y)->Long.compare(y.time,x.time));
     Similarity<Item> matcher=new Similarity<>();
     ArrayList<Item> first=new ArrayList<>(),second=new ArrayList<>();
     int checked=0,failed=0;
     for(Item x:input){
       if(signal.isCanceled())return;
       try{
         Bitmap thumb=a.getContentResolver().loadThumbnail(x.uri,new android.util.Size(128,128),signal);
         if(thumb.getConfig()==Bitmap.Config.HARDWARE)thumb=thumb.copy(Bitmap.Config.ARGB_8888,false);
         Bitmap tiny=Bitmap.createScaledBitmap(thumb,64,64,true);
         for(int side=32;side>=8;side/=2)tiny=Bitmap.createScaledBitmap(tiny,side,side,true);
         int[] pixels=new int[64];
         tiny.getPixels(pixels,0,8,0,0,8,8);
         Item y=matcher.offer(x,pixels);
         if(y!=null){first.add(y);second.add(x);}
       }catch(Exception e){if(signal.isCanceled())return;failed++;}
       checked++;
       if(first.size()>=30)break;
       if(checked%20==0){
         String progress=checked+" / "+input.size()+" photos   ·   "+first.size()+" pairs";
         a.runOnUiThread(()->{if(!signal.isCanceled())msg.setText(progress);});
       }
     }
     int missed=failed;
     a.runOnUiThread(()->{
       if(signal.isCanceled()||a.rounds!=this)return;
       pending=null;job=null;
       if(missed>0)a.note(missed+" photos could not be read");
       originals.addAll(first);deck.addAll(second);begin();
     });
   });
 }
 void swapPair(){
   int i=moves.size();
   Item old=originals.set(i,deck.get(i));deck.set(i,old);draw();
 }
 void burst(){
   ArrayList<ArrayList<Item>> groups=new ArrayList<>();
   ArrayList<Item> g=new ArrayList<>();
   for(Item x:deck){
     if(g.isEmpty()||!g.get(0).path.equals(x.path)||x.time-g.get(0).time>30000||g.size()==20){
       g=new ArrayList<>();g.add(x);
     }else{g.add(x);if(g.size()==2)groups.add(g);}
   }
   deck.clear();if(!groups.isEmpty())deck.addAll(groups.get(new Random().nextInt(groups.size())));
 }
 void begin(){
   if(deck.isEmpty()){
     base(title);panel.addView(text(mode==13?"No similar pairs found among accessible, unqueued photos.":mode==4?"No exact copies found."+(errors>0?" Some files could not be read.":""):mode==11?"No photos from the same folder within 30 seconds.":"No matching unqueued media. Try another quest or check access.",18,WHITE));
     panel.addView(btn("Other quests",this::menu));return;
   }
   draw();if(deadline>0)tick();
 }
 void tick(){
   if(summary||mode!=1||a.rounds!=this)return;
   long left=(deadline-SystemClock.elapsedRealtime()+999)/1000;
   if(left<=0){finish();return;}
   clock.setText(String.format(Locale.US,"%d:%02d left   ·   %d reviewed",left/60,left%60,moves.size()));
   timer.postDelayed(this::tick,250);
 }
 ArrayList<Item> originals=new ArrayList<>();
 void duplicates(){
   originals.clear();base(title);TextView msg=text("Comparing same-size files on this phone…",16,MUTE);panel.addView(msg);
   panel.addView(btn("Cancel",this::menu));
   ArrayList<Item> input=new ArrayList<>(deck);deck.clear();
   job=a.worker.submit(()->{
     Map<Long,List<Item>> bySize=new LinkedHashMap<>();
     for(Item x:input)if(x.bytes>0)bySize.computeIfAbsent(x.bytes,k->new ArrayList<>()).add(x);
     ArrayList<Item> copies=new ArrayList<>(),refs=new ArrayList<>();
     int failed=0;
     outer:for(List<Item> bucket:bySize.values()){
       if(Thread.currentThread().isInterrupted())return;
       if(bucket.size()<2)continue;
       ArrayList<Item> unique=new ArrayList<>();
       for(Item x:bucket){
         boolean found=false;
         for(Item y:unique){
           if(Thread.currentThread().isInterrupted())return;
           try(InputStream p=a.getContentResolver().openInputStream(x.uri);InputStream q=a.getContentResolver().openInputStream(y.uri)){
             if(p!=null&&q!=null&&same(p,q,x.bytes)){copies.add(x);refs.add(y);found=true;break;}
           }catch(Exception e){failed++;break;}
         }
         if(!found)unique.add(x);
         if(copies.size()==20)break outer;
       }
     }
     final int skipped=failed;
     a.runOnUiThread(()->{if(a.rounds==this&&panel.indexOfChild(msg)>=0&&mode==4){job=null;errors=skipped;deck.addAll(copies);originals.addAll(refs);begin();}});
   });
 }
 int goal(){return mode==11?deck.size()-1:deck.size();}
 Item current(){return deck.get(moves.size()+(mode==11?1:0));}
 LinearLayout card(Item x,String heading){
   LinearLayout l=a.box(false);l.setBackground(a.bg(CARD));l.setPadding(dp(7),dp(6),dp(7),dp(6));
   l.addView(text((a.locked(x)?"◆ ":"")+heading,13,MINT));
   ImageView img=new ImageView(a);img.setContentDescription(x.name);a.flex(l,img);a.image(x,img,900);
   TextView name=text(x.name,14,WHITE);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);l.addView(name);
   TextView path=text(x.path,12,MUTE);path.setSingleLine();path.setEllipsize(android.text.TextUtils.TruncateAt.START);l.addView(path);
   l.addView(text(stamp(x)+"  ·  "+size(x.bytes),12,MUTE));
   l.setOnClickListener(v->a.preview(x));l.setSoundEffectsEnabled(sound);return l;
 }
 static final int KEEP_PAIR=0,REMOVE_B=1,REMOVE_A=2,DEFER_PAIR=3,REMOVE_PAIR=4;
 LinearLayout photoCard(Item x,Item peer,String side){
   LinearLayout l=a.box(false);l.setBackground(a.bg(CARD));l.setPadding(dp(4),0,dp(4),dp(4));
   TextView info=btn(side+" info"+(a.locked(x)?"  ·  Protected":""),()->new Viewer(a).info(x));
   info.setPadding(0,0,0,0);l.addView(info);
   TextView name=a.label(x.name,14,WHITE);name.setGravity(Gravity.CENTER);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
   l.addView(name);l.addView(a.photoStats(x,peer));
   ImageView image=new ImageView(a);image.setContentDescription("Open "+side+" "+x.name);
   a.flex(l,image);a.image(x,image,900);l.setOnClickListener(v->a.preview(x));return l;
 }
 void discardButton(LinearLayout row,String label,int code,boolean locked){
   TextView t=btn(label,()->move(code));t.setPadding(0,0,0,0);
   t.setTextColor(BG==0xfff4faf8?0xff9e2424:0xffffaea5);
   t.setEnabled(!locked);t.setAlpha(locked?.45f:1);a.flex(row,t);
 }
 void draw(){
   if(moves.size()>=goal()){finish();return;}
   summary=false;base(title);int n=moves.size();
   clock=text((n+1)+" / "+goal()+"   ·   "+a.chosen.size()+" queued",14,MUTE);panel.addView(clock);
   meter=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);meter.setMax(goal());
   meter.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));meter.setProgress(Math.max(0,n-1));meter.setProgress(n,true);panel.addView(meter,-1,dp(10));
   Item x=current();
   if(mode==11||mode==4||mode==10||mode==13){
     boolean contest=mode==11;
     Item ref=contest?deck.get(leader):(mode==4||mode==13)?originals.get(n):deck.get(1-n);
     LinearLayout pair=a.box(true);a.flex(panel,pair);
     LinearLayout left=mode==13?photoCard(ref,x,"A"):card(ref,contest?"A   ·   Leading":mode==4?"A   ·   Keep":"A   ·   Compare");
     LinearLayout right=mode==13?photoCard(x,ref,"B"):card(x,contest?"B   ·   Challenger":"B   ·   Review");
     pair.addView(left,new LinearLayout.LayoutParams(0,-1,1));pair.addView(new View(a),dp(6),1);pair.addView(right,new LinearLayout.LayoutParams(0,-1,1));
     LinearLayout tools=a.box(true);panel.addView(tools);
     if(mode==13)a.flex(tools,btn("Swap",this::swapPair));
     if(!ref.video&&!x.video)a.flex(tools,a.primary("Compare",()->new Viewer(a).open(ref,x)));
     if(mode==13){
       a.flex(tools,a.statsButton(this::draw));
       LinearLayout trash=a.box(true);panel.addView(trash);
       discardButton(trash,"Discard A",REMOVE_A,a.locked(ref));
       discardButton(trash,"Discard B",REMOVE_B,a.locked(x));
       discardButton(trash,"Discard both",REMOVE_PAIR,a.locked(ref)||a.locked(x));
       panel.addView(text("Discards go to Review. Protected photos stay safe.",12,MUTE));
     }else panel.addView(text(contest?"Choose a favorite. Both files stay.":mode==4?"Byte match. Only B can be queued here.":"Decide on B. Tap either photo to enlarge.",13,MUTE));
   }else{
     LinearLayout tile=card(x,x.video?String.format(Locale.US,"▶  %d:%02d    ·    Tap to play",x.seconds/60,x.seconds%60):"PHOTO    ·    Tap to enlarge");
     a.flex(panel,tile);swipe(tile);
     if(mode==14)panel.addView(text("Swipe or tap. Hold a button for the full path.",14,MUTE));
   }
   LinearLayout buttons=a.box(true);panel.addView(buttons);
   if(a.left)buttons.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
   if(mode==14){
     for(int i:new int[]{1,3,2,0}){
       int k=i;String path=paths[k];
       String shortName=path==null?"Later":new File(path).getName();
       TextView b=btn(shortName,()->move(k));a.swipeButton(b,k);b.setSingleLine();
       b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setContentDescription(labels[k]+", "+direction(k));
       b.setOnLongClickListener(v->{a.note(direction(k));return true;});a.flex(buttons,b);
     }
   }
   else if(mode==11){a.flex(buttons,btn("Choose A",()->move(0)));a.flex(buttons,btn("Choose B",()->move(1)));}
   else if(mode==13){
     a.flex(buttons,btn("Keep both",()->move(KEEP_PAIR)));
     a.flex(buttons,btn("Decide later",()->move(DEFER_PAIR)));
   }else for(int i:new int[]{1,3,2,0}){
     int k=i;TextView t=btn(names[k],()->move(k));if(mode!=4&&mode!=10)a.swipeButton(t,k);
     else t.setBackground(a.bg(CARD));
     a.flex(buttons,t);
   }
   LinearLayout foot=a.box(true);panel.addView(foot);
   TextView undo=btn("↶  Undo",this::undo);undo.setEnabled(n>0);undo.setAlpha(n>0?1:.4f);a.flex(foot,undo);
   a.flex(foot,btn("Finish round",this::finish));
 }
 void swipe(LinearLayout tile){
   tile.setOnTouchListener(new View.OnTouchListener(){
     float x,y;
     public boolean onTouch(View v,MotionEvent e){
       float dx=e.getRawX()-x,dy=e.getRawY()-y;int dir=gesture(dx,dy,dp(a.sensitivity));
       switch(e.getActionMasked()){
         case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();return true;
         case MotionEvent.ACTION_MOVE:
           v.setTranslationX(dx*.52f);v.setTranslationY(dy*.32f);v.setRotation(dx/dp(35));
           if(mode!=1)clock.setText(dir<0?(moves.size()+1)+" / "+goal():"Release to "+(mode==14?direction(dir):names[dir].toLowerCase(Locale.ROOT)));
           return true;
         case MotionEvent.ACTION_UP:
           if(dir>=0&&!summary){v.setTranslationX(0);v.setTranslationY(0);v.setRotation(0);move(dir);return true;}
           if(Math.hypot(dx,dy)<dp(10))v.performClick();
         case MotionEvent.ACTION_CANCEL:v.animate().translationX(0).translationY(0).rotation(0).setDuration(140);return true;
       }return true;
     }
   });
 }
 void move(int d){
   if(summary||moves.size()>=goal())return;
   if(mode==11){if(d==1)leader=moves.size()+1;}
   else if(mode==13){
     Item first=originals.get(moves.size()),second=current();
     ArrayList<Item> pair=new ArrayList<>(Arrays.asList(first,second));
     if(d==REMOVE_A)pair.remove(second);
     if(d==REMOVE_B)pair.remove(first);
     int action=d==KEEP_PAIR?Decisions.KEEP:d==DEFER_PAIR?Decisions.LATER:Decisions.TRASH;
     if(action!=Decisions.TRASH)pair.removeIf(a::locked);
     if(pair.isEmpty())a.plan.change(pair,action,"");
     else if(!a.decide(pair,action,""))return;
   }else {
     List<Item> targets=Collections.singletonList(current());
     int action=mode==14?(paths[d]==null?3:4):d;
     if(action==0){
       targets=new ArrayList<>(targets);
       targets.removeIf(x->a.plan.kind(x)==2);
     }
     if(targets.isEmpty())a.plan.change(targets,0,"");
     else if(!a.decide(targets,action,mode==14&&paths[d]!=null?paths[d]:""))return;
   }
   if(haptics)panel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
   if(sound)panel.playSoundEffect(SoundEffectConstants.CLICK);
   moves.add(d);draw();
 }
 void undo(){
   if(moves.isEmpty()||mode!=11&&a.plan.history.isEmpty())return;
   int d=moves.remove(moves.size()-1);
   if(mode==11){leader=moves.lastIndexOf(1)+1;}
   else a.undo();
   draw();
 }
 void finish(){
   if(summary)return;
   stop();summary=true;base("Round summary");
   LinearLayout l=scroll();int n=moves.size();long volume=0,queued=0;int[] counts=new int[5];
   for(int i=0;i<n;i++){
     Item x=deck.get(i);volume+=x.bytes;if(mode==13){
       Item first=originals.get(i);volume+=first.bytes;
       for(Item photo:new Item[]{first,x}){
         if(a.chosen.contains(photo.uri)){queued+=photo.bytes;counts[1]++;}
         else if(a.plan.kind(photo)==Decisions.LATER)counts[3]++;
         else if(a.locked(photo))counts[0]++;
       }
       continue;
     }
     int d=moves.get(i);counts[d]++;if(d==1)queued+=x.bytes;
   }
   TextView big=text(mode==11?n+" matchups":mode==13?n+" pairs reviewed":n+" reviewed",30,MINT);l.addView(big);
   big.setAlpha(0);big.setTranslationY(dp(10));big.animate().alpha(1).translationY(0).setDuration(350);
   if(n>0&&haptics)panel.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
   if(mode==14){
     l.addView(text("Confirm moves in Review. Later leaves photos in place.",16,MINT));
     for(int k=0;k<4;k++)if(counts[k]>0)l.addView(text(labels[k]+"  ·  "+direction(k)+"  ·  "+counts[k],15,WHITE));
   }
   else if(mode==13){
     l.addView(text(counts[1]+" queued for Trash  ·  "+size(queued),17,WHITE));
     l.addView(text(counts[0]+" protected  ·  "+counts[3]+" later",15,MUTE));
     l.addView(text("Check your choices in Review. Nothing has been deleted.",14,MUTE));
   }
   else if(mode==11){
     l.addView(text(n==goal()?"Your winner  ·  Both sides kept":"Current leader  ·  All files kept",16,WHITE));
     l.addView(card(deck.get(leader),"★  Session pick"),-1,dp(300));
   }else{
     l.addView(text(size(volume)+" reviewed   ·   "+size(queued)+" queued",16,WHITE));
     ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);l.addView(bar,-1,dp(18));
     bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffba9d));
     int ratio=(int)(1000.0*queued/Math.max(1,volume));bar.post(()->bar.setProgress(ratio,true));
     l.addView(text(counts[0]+" kept   ·   "+counts[2]+" starred   ·   "+counts[3]+" later",15,MUTE));
     l.addView(text("Nothing deleted. Queue totals are estimates. Review all choices before finishing your session.",14,MUTE));
     for(int k:new int[]{2,3})if(counts[k]>0){
       l.addView(text(k==2?"★  Starred":"Later",18,MINT));
       for(int i=0;i<n;i++)if(moves.get(i)==k){Item x=deck.get(i);l.addView(btn(x.name,()->a.preview(x)));}
     }
   }
   if(n>0&&mode!=1)l.addView(btn("Undo last decision",this::undo));
   if(!a.plan.entries.isEmpty()){
     TextView review=btn("Review session  ·  "+a.plan.entries.size(),()->exit(true));review.setBackground(a.bg(MINT));review.setTextColor(BG);panel.addView(review);
   }
   panel.addView(btn("More quests",this::menu));
 }
}

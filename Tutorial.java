package app.nazar.media.preview;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static app.nazar.media.preview.Main.*;

final class Tutorial {
 final Main a;
 final String[] names={"Sunset ridge","Morning hills","Moonlit sail"};
 final String[] actions={"Keep","Discard","Favorite","Later"};
 final String[] results={"Protected for this session. To keep it protected next time, enable saved Keeps in Settings.",
   "Queued for Trash. Nothing is deleted yet. Undo brings this card back.",
   "Queued as a gallery favorite. The star appears only after approval.",
   "Set aside until you finish. Later makes no gallery changes."};
 final int[] decisions=new int[3];
 final boolean[] include={true,true,true};
 final Bitmap[] cards=new Bitmap[3];
 int count;
 boolean reviewing,completed;
 Tutorial(Main a){this.a=a;}
 void exit(){a.navigate(a.page==3?3:0);}
 void back(){if(completed){exit();return;}if(reviewing){reviewing=false;start();}else exit();}
 void choose(int k){
   if(count>=3)return;
   include[count]=true;decisions[count++]=k;start();
 }
 void undo(){if(count>0)count--;reviewing=false;start();}
 void start(){
   a.tutorial=this;
   LinearLayout root=a.box(false);a.show(root);
   LinearLayout header=a.box(true);root.addView(header);
   a.flex(header,a.label("First Steps  ·  "+count+"/3",20,WHITE));
   header.addView(a.btn("Exit practice",this::exit));
   ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
   progress.setMax(3);progress.setProgress(count);root.addView(progress);
   root.addView(a.label("Practice photos only  ·  Your gallery is untouched",13,MUTE));
   if(reviewing){review(root);return;}
   if(count>0)root.addView(a.label(names[count-1]+"  ·  "+results[decisions[count-1]],15,MINT));
   if(count==3){
     LinearLayout body=a.scroll(root);
     body.addView(a.label("Ready to review",22,WHITE));
     body.addView(a.label("Tap End to check your choices. You can still leave a photo out before confirming.",16,MUTE));
     for(int i=0;i<count;i++)a.flex(sampleRow(body,i),a.label(names[i]+"   ·   "+actions[decisions[i]],16,WHITE));
   }else{
     root.addView(a.label(names[count],20,WHITE));
     root.addView(a.label(new String[]{"Try swiping right to protect this sunset, or tap any action below.",
       "Try swiping left, then Undo. Discard only queues the photo for review.",
       "Swipe down to decide later or up to mark a favorite."}[count],15,WHITE));
     ImageView card=new ImageView(a);card.setContentDescription(names[count]);
     if(cards[count]==null)cards[count]=sample(count);
     card.setImageBitmap(cards[count]);card.setBackground(a.bg(CARD));a.flex(root,card);
     TextView hint=a.label("Swipe the photo or tap an action",14,MINT);hint.setGravity(Gravity.CENTER);root.addView(hint);
     card.setOnTouchListener(new View.OnTouchListener(){
       float x,y;
       public boolean onTouch(View v,MotionEvent e){
         if(e.getActionMasked()==0){x=e.getRawX();y=e.getRawY();return true;}
         float dx=e.getRawX()-x,dy=e.getRawY()-y;
         int k=Logic.gesture(dx,dy,a.dp(a.sensitivity));
         if(e.getActionMasked()==2){
           v.setTranslationX(dx*.4f);v.setTranslationY(dy*.25f);
           hint.setText(k<0?"Keep dragging to choose":"Release for "+actions[k]);
         }else{
           v.setTranslationX(0);v.setTranslationY(0);
           if(e.getActionMasked()==1&&k>=0)choose(k);
           else hint.setText("Swipe the photo or tap an action");
         }
         return true;
       }
     });
     LinearLayout row=a.box(true);root.addView(row);if(a.left)row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
     for(int i:new int[]{1,3,2,0}){int k=i;TextView b=a.btn(actions[k],()->choose(k));a.swipeButton(b,k);a.flex(row,b);}
   }
   LinearLayout foot=a.box(true);root.addView(foot);
   TextView undo=a.btn("Undo",this::undo);undo.setEnabled(count>0);undo.setAlpha(count>0?1:.4f);a.flex(foot,undo);
   if(count>0)a.flex(foot,a.primary("End",()->{reviewing=true;start();}));
 }
 LinearLayout sampleRow(LinearLayout body,int index){
   LinearLayout row=a.box(true);body.addView(row);
   row.setPadding(0,a.dp(4),0,a.dp(4));
   ImageView thumb=new ImageView(a);thumb.setImageBitmap(cards[index]);
   thumb.setContentDescription("Enlarge "+names[index]);
   thumb.setOnClickListener(v->{
     ImageView large=new ImageView(a);large.setImageBitmap(cards[index]);large.setAdjustViewBounds(true);
     new android.app.AlertDialog.Builder(a).setTitle(names[index]+"  ·  "+actions[decisions[index]])
       .setView(large).setPositiveButton("Close",null).show();
   });
   row.addView(thumb,a.dp(72),a.dp(72));return row;
 }
 void review(LinearLayout root){
   LinearLayout body=a.scroll(root);
   body.addView(a.label("Review practice choices",20,WHITE));
   body.addView(a.label("Tap a photo to enlarge it. Uncheck its name to skip it.",15,MUTE));
   int trash=0,chosen=0;
   for(int i=0;i<count;i++){
     int k=i;CheckBox b=new CheckBox(a);b.setTextColor(WHITE);b.setMinHeight(a.dp(48));
     b.setText(names[i]+"  ·  "+actions[decisions[i]]);b.setChecked(include[i]);
     b.setOnClickListener(v->{include[k]=b.isChecked();start();});a.flex(sampleRow(body,i),b);
     if(include[i]){chosen++;if(decisions[i]==1)trash++;}
   }
   body.addView(a.label(chosen+" selected  ·  "+trash+" queued for Trash",16,MINT));
   body.addView(a.label("Trash can still use space. Crops and trimmed clips save separately as soon as you confirm Save copy.",15,MUTE));
   root.addView(a.btn("Back to cards",this::back));
   root.addView(a.primary("Finish practice",()->{
     a.hidePractice();completed=true;offerQuests();
   }));
 }
 void suggest(LinearLayout body,String name,String hint,int mode){
   LinearLayout card=a.box(false);card.setPadding(a.dp(16),a.dp(12),a.dp(16),a.dp(12));
   card.setBackground(a.bg(CARD));card.setFocusable(true);
   TextView title=a.label(name,18,MINT);title.setTypeface(Typeface.DEFAULT_BOLD);
   card.addView(title);card.addView(a.label(hint,15,WHITE));
   card.setOnClickListener(v->{a.navigate(1);a.rounds.start(mode,name);});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=a.dp(10);body.addView(card,p);
 }
 void offerQuests(){
   LinearLayout root=a.box(false);a.show(root);
   LinearLayout body=a.scroll(root);
   body.addView(a.label("Practice complete",16,MINT));
   body.addView(a.label("Try a quest?",26,WHITE));
   if(!a.available()){
     body.addView(a.label("Quick Draw gives you two minutes to sort your own photos and videos. Choose what the app can access to see available quests.",16,MUTE));
     body.addView(a.primary("Choose media access",()->{a.navigate(0);a.questsAfterAccess=true;a.permissions();}));
   }else if(a.busy){
     body.addView(a.label("Checking your library for quests…",16,MUTE));
   }else{
     int eligible=0,videos=0,photos=0;
     for(Item x:a.all)if(!a.locked(x)&&a.plan.kind(x)<0){
       eligible++;if(x.video)videos++;else photos++;
       if(videos>=1&&photos>=2)break;
     }
     if(eligible>0){
       body.addView(a.label("These rounds use your library. Review your choices before anything moves to Trash.",15,MUTE));
       suggest(body,"Quick Draw","Swipe through shuffled photos and videos for two minutes.",1);
       if(videos>0)suggest(body,"Heavy Hitters","Start with your largest videos.",0);
       if(photos>=2)suggest(body,"Lookalikes","Compare similar photos side by side.",13);
       else if(eligible>1)suggest(body,"Memory Roulette","Revisit up to 20 random files at your own pace.",5);
     }else body.addView(a.label("There are no unreviewed files available. You can choose a quest later from the Quests tab.",16,MUTE));
     body.addView(a.btn("See all quests",()->a.navigate(1)));
   }
   root.addView(a.btn("Not now",this::exit));
 }
 Bitmap sample(int index){boolean sunset=index==0;
   Bitmap b=Bitmap.createBitmap(480,540,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(1);
   p.setShader(new LinearGradient(0,0,0,390,sunset?0xff594780:0xff398acf,sunset?0xffff9974:0xffbcf3ec,Shader.TileMode.CLAMP));
   c.drawRect(0,0,480,540,p);p.setShader(null);p.setColor(0xffffe6aa);c.drawCircle(320,sunset?310:135,59,p);
   for(int i=0;i<3;i++){p.setColor(new int[]{0xff426278,0xff254559,0xff163248}[i]);Path path=new Path();path.moveTo(0,540);
     for(int x=0;x<=480;x+=4)path.lineTo(x,(float)(323+i*66+53*Math.sin(i*2+x*.013)));
     path.lineTo(480,540);path.close();c.drawPath(path,p);}
   if(index==2){
     p.setShader(new LinearGradient(0,0,0,540,new int[]{0xff12204d,0xff8569a7,0xffefafa5,0xff32547a,0xff0a2744},new float[]{0,.43f,.6f,.61f,1},Shader.TileMode.CLAMP));
     c.drawRect(0,0,480,540,p);p.setShader(null);
     java.util.Random rand=new java.util.Random(31);
     p.setColor(0xfffdf1d4);
     for(int i=0;i<52;i++)c.drawCircle(rand.nextInt(480),rand.nextInt(170),1+rand.nextFloat()*1.4f,p);
     c.drawCircle(348,124,54,p);
     for(int i=0;i<100;i++){
       int y=335+rand.nextInt(195),x=rand.nextInt(480);
       p.setColor(Math.abs(x-335)<40?0xaaffdaac:0x605c99bd);
       c.drawRoundRect(x,y,x+rand.nextInt(36)+4,y+3,2,2,p);
     }
     p.setColor(0xff13243e);c.drawRect(181,141,187,373,p);
     Path sail=new Path();sail.moveTo(176,153);sail.quadTo(75,220,62,346);sail.lineTo(176,333);sail.close();
     p.setColor(0xffffeed0);c.drawPath(sail,p);
     sail.reset();sail.moveTo(193,181);sail.lineTo(290,345);sail.lineTo(193,334);sail.close();
     p.setColor(0xffffa077);c.drawPath(sail,p);
     Path hull=new Path();hull.moveTo(47,360);hull.lineTo(314,360);hull.lineTo(270,399);hull.lineTo(77,399);hull.close();
     p.setColor(0xff101e35);c.drawPath(hull,p);p.setColor(0xffeb9569);c.drawRect(53,365,302,370,p);
   }
   return b;
 }
}

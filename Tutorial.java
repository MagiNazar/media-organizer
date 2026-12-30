package app.nazar.media.preview;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static app.nazar.media.preview.Main.*;

final class Tutorial {
 final Main a;
 final String[] names={"Sunset ridge","Morning trail","Trail map"};
 final String[] actions={"Keep","Discard","Favorite","Later"};
 final String[] results={"Protected for this session. To keep it protected next time, enable saved Keeps in Settings.",
   "Queued for Trash. Nothing is deleted yet. Undo brings this card back.",
   "Queued as a gallery favorite. The star appears only after approval.",
   "Set aside until you finish. Later makes no gallery changes."};
 final int[] decisions=new int[3];
 final boolean[] include={true,true,true};
 final Bitmap[] cards=new Bitmap[3];
 int count;
 boolean reviewing;
 Tutorial(Main a){this.a=a;}
 void exit(){a.navigate(a.page==3?3:0);}
 void back(){if(reviewing){reviewing=false;start();}else exit();}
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
     exit();a.note("Practice complete. Try Quick Draw in Discover to sort your own photos.");
   }));
 }
 Bitmap sample(int index){boolean sunset=index==0;
   Bitmap b=Bitmap.createBitmap(480,540,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(1);
   p.setShader(new LinearGradient(0,0,0,390,sunset?0xff594780:0xff398acf,sunset?0xffff9974:0xffbcf3ec,Shader.TileMode.CLAMP));
   c.drawRect(0,0,480,540,p);p.setShader(null);p.setColor(0xffffe6aa);c.drawCircle(320,sunset?310:135,59,p);
   for(int i=0;i<3;i++){p.setColor(new int[]{0xff426278,0xff254559,0xff163248}[i]);Path path=new Path();path.moveTo(0,540);
     for(int x=0;x<=480;x+=4)path.lineTo(x,(float)(323+i*66+53*Math.sin(i*2+x*.013)));
     path.lineTo(480,540);path.close();c.drawPath(path,p);}
   if(index==2){p.setColor(0xfff8e7bf);c.drawRect(56,54,424,470,p);p.setColor(0xffb24d39);p.setStrokeWidth(9);for(int i=0;i<7;i++)c.drawLine(104+i*40,380-i*39,144+i*40,341-i*39,p);c.drawCircle(384,107,21,p);p.setTextSize(30);c.drawText("RIDGE TRAIL",90,130,p);}return b;
 }
}

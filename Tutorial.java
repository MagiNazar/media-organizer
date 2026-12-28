package app.nazar.media.preview;
import android.graphics.*;
import android.widget.*;
import java.util.*;
import static app.nazar.media.preview.Main.*;
final class Tutorial {
 final Main a;
 int step;
 final String[] tasks={"Protect this sample from cleanup","Star a favorite","Set this one aside","Queue a sample for disposal","Reverse that last choice","Compare the skies and choose the sunset","Move a sample into Trips","Inspect your practice choices","Practice complete"};
 final String[] actions={"Keep","Favorite","Later","Discard","Undo","Sunset","Trips","Review","Finish"};
 final String[] other={"Later","Discard","Keep","Favorite","Discard","Daylight","School","Later",""};
 Tutorial(Main a){this.a=a;}
 void start(){
   if(a.rounds!=null)a.rounds.close();
   LinearLayout root=a.box(false);a.show(root);
   root.addView(a.label("First Steps  ·  "+(step+1)+" / 9",22,WHITE));
   root.addView(a.label("Practice only. No gallery access or changes.",14,MUTE));
   LinearLayout pics=a.box(true);a.flex(root,pics);
   int n=step==5?2:1;
   for(int i=0;i<n;i++){
     ImageView image=new ImageView(a);image.setImageBitmap(sample(step==5?i==1:step%2==0));pics.addView(image,new LinearLayout.LayoutParams(0,-1,1));
   }
   root.addView(a.label(tasks[step],18,WHITE));
   if(step==8)root.addView(a.label("Protected 1 · Favorite 1 · Later 1 · Trips 1 · Discard 0",15,MINT));
   LinearLayout row=a.box(true);root.addView(row);
   TextView correct=a.btn(actions[step],()->{if(step==8)a.navigate(0);else{step++;start();}});
   if(step<8)a.flex(row,a.btn(other[step],()->a.note("Try "+actions[step]+" instead")));
   row.addView(correct,step%2,new LinearLayout.LayoutParams(0,-2,1));
   root.addView(a.btn("Skip tutorial",()->a.navigate(0)));
 }
 Bitmap sample(boolean sunset){
   Bitmap b=Bitmap.createBitmap(480,540,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(1);
   p.setShader(new LinearGradient(0,0,0,390,sunset?0xff594780:0xff398acf,sunset?0xffff9974:0xffbcf3ec,Shader.TileMode.CLAMP));
   c.drawRect(0,0,480,540,p);p.setShader(null);p.setColor(0xffffe6aa);c.drawCircle(320,sunset?310:135,59,p);
   for(int i=0;i<3;i++){p.setColor(new int[]{0xff426278,0xff254559,0xff163248}[i]);Path path=new Path();path.moveTo(0,540);
     for(int x=0;x<=480;x+=4)path.lineTo(x,(float)(323+i*66+53*Math.sin(i*2+x*.013)));
     path.lineTo(480,540);path.close();c.drawPath(path,p);}
   return b;
 }
}

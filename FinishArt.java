package app.nazar.media.preview;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;

// A short, local illustration of confirmed actions. No media enters the animation.
final class FinishArt extends View {
    private final boolean filing, sweeping;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator motion=ValueAnimator.ofFloat(0,1);
    private float progress=1;

    FinishArt(Main a,boolean filing,boolean sweeping){
        super(a);
        this.filing=filing;this.sweeping=sweeping;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        motion.setDuration(filing&&sweeping?1900:1300);
        motion.setInterpolator(new android.view.animation.LinearInterpolator());
        motion.addUpdateListener(v->{progress=(float)v.getAnimatedValue();invalidate();});
    }
    protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(ValueAnimator.areAnimatorsEnabled())motion.start();
    }
    protected void onDetachedFromWindow(){motion.cancel();super.onDetachedFromWindow();}
    private float ease(float f){
        float x=Math.min(1,Math.max(0,f));return x*x*(3-2*x);
    }
    private void box(Canvas c,float x,float y,float w,float h,float r,int color){
        paint.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,paint);
    }
    protected void onDraw(Canvas c){
        float s=Math.min(getWidth()/300f,getHeight()/170f);
        c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(s,s);c.translate(-150,-85);
        box(c,19,145,262,3,1.5f,0x66568792);
        if(filing){
            c.save();c.translate(sweeping?-54:0,0);
            float t=progress*(sweeping?1.6f:1);
            box(c,100,54,100,91,10,0xff185560);
            box(c,107,96,86,41,5,0xff318880);
            box(c,137,107,26,5,2,0xffbbf4d9);
            box(c,107,60,86,30,5,0xff0d353f);
            for(int i=0;i<3;i++){
                float p=ease((t-i*.16f)/.47f);
                c.save();c.clipRect(0,0,300,90);
                c.translate(150+(i-1)*77*(1-p),-30+114*p);
                c.rotate((i-1)*28*(1-p));
                box(c,-25,-21,50,43,4,i==1?0xffffcd79:0xffe4f8f0);
                box(c,-18,-14,30,6,2,0xff467d8c);
                box(c,-18,-4,20,3,1,0xff71a3b2);c.restore();
            }
            float shut=ease((t-.76f)/.24f);
            box(c,96+11*shut,80-20*shut,108-22*shut,32,5,0xff49ae9d);
            box(c,137,89-20*shut,26,5,2,0xffe0ffed);
            c.restore();
        }
        if(sweeping){
            float t=ease(filing?(progress-.36f)/.64f:progress);
            float x=(filing?207:90)+(filing?65:122)*t;
            for(int i=0;i<7;i++){
                float start=(filing?208:100)+i*(filing?8:16);
                float away=Math.max(0,x-start+17);
                if(away>40)continue;
                box(c,start+away,137-(i%3)*4-7*(float)Math.sin(away*.07f),6,5,2,0xffe29044);
            }
            c.save();c.translate(x,133);c.rotate(-27+16*(float)Math.sin(Math.PI*t));
            box(c,-4,-120,8,107,4,0xffac6c48);
            for(int i=-3;i<=3;i++)box(c,i*6-4,-17,7,27-Math.abs(i),3,i%2==0?0xffffbf54:0xffffdf84);
            box(c,-22,-25,44,13,5,0xff268b80);c.restore();
        }
        float pop=ease((progress-.82f)/.18f);
        c.translate(filing&&!sweeping?220:149,48);c.scale(pop,pop);
        box(c,-3,-13,6,26,3,0xffe9a836);box(c,-13,-3,26,6,3,0xffe9a836);
        c.restore();
    }
}

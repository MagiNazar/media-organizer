package app.nazar.media.preview;
import java.util.Locale;
class Logic {
 static int skip(int pos,int delta,int duration){return (int)Math.max(0,Math.min((long)duration,(long)pos+delta));}
 static boolean validRange(int start,int end,int duration){return start>=0&&end<=duration&&end-start>=500;}

 static String size(long n){
   int u=0; double v=n;
   while(v>=1000 && u<4){u++;v/=1000;}
   return String.format(Locale.US,v<10 && u>0?"%.2f %s":"%.0f %s",v,new String[]{"B","KB","MB","GB","TB"}[u]);
 }
 static boolean match(int f,boolean video,String path){
   switch(f){
    case 1:return video;
    case 2:return !video;
    case 3:return path.toLowerCase(Locale.ROOT).contains("screenshot");
    default:return true;
   }
 }
 static int gesture(float x,float y,float threshold){
   if(Math.max(Math.abs(x),Math.abs(y))<threshold)return -1;
   return Math.abs(x)>Math.abs(y)?(x>0?0:1):(y<0?2:3);
 }
 static int fill(java.io.InputStream in,byte[] data)throws java.io.IOException{
   int n=0;
   while(n<data.length){
     int r=in.read(data,n,data.length-n);
     if(r<0)break;
     if(r==0)throw new java.io.IOException();
     n+=r;
   }
   return n;
 }
 static boolean same(java.io.InputStream a,java.io.InputStream b,long length)throws java.io.IOException{
   byte[] x=new byte[65536],y=new byte[65536];long count=0;
   while(!Thread.currentThread().isInterrupted()){
     int n=fill(a,x);
     if(n!=fill(b,y))return false;
     if(n==0)return count==length && count>0;
     if(!java.util.Arrays.equals(x,y))return false;
     count+=n;
   }
   return false;
 }
 static boolean anniversary(java.time.LocalDate d,java.time.LocalDate today){
   return d.getYear()<today.getYear() && d.getDayOfYear()>0 && d.getMonth()==today.getMonth() && d.getDayOfMonth()==today.getDayOfMonth();
 }
}

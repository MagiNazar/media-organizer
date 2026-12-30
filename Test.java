package app.nazar.media.preview;
import static app.nazar.media.preview.Logic.*;
class Test {
 public static void main(String[] a) throws Exception {
 assert size(0).equals("0 B");
 assert size(1500000000L).equals("1.50 GB");
 assert size(4294967296L).equals("4.29 GB");
 assert match(0,true,"") && match(0,false,"");
 assert match(1,true,"") && !match(1,false,"");
 assert !match(2,true,"") && match(2,false,"");
 assert match(3,false,"Pictures/Screenshots/a.png") && !match(3,false,"DCIM/photo.jpg");
 assert gesture(67,0,68)==-1;
 assert gesture(68,4,68)==0;
 assert gesture(-87,60,68)==1;
 assert gesture(-87,-100,68)==2;
 assert gesture(0,100,68)==3;
 java.time.LocalDate d=java.time.LocalDate.of(2024,2,29);
 assert anniversary(d.minusYears(4),d);
 assert !anniversary(d,d);
 assert !anniversary(d.minusDays(1),d);
 for(int len:new int[]{1,65535,65536,65537,200000}){
   byte[] x=new byte[len];new java.util.Random(7).nextBytes(x);
   byte[] y=x.clone();
   assert same(stream(x),stream(y),len);
   assert !same(stream(x),stream(y),len+1);
   y[len-1]^=1;
   assert !same(stream(x),stream(y),len);
 }
 assert !same(stream(new byte[0]),stream(new byte[0]),0);
 Similarity<String> matcher=new Similarity<>();
 int[] picture=new int[64],lighter=new int[64],other=new int[64];
 for(int i=0;i<64;i++){
   int v=(i%8)*25+15;
   picture[i]=v*0x010101;
   lighter[i]=(v+20+i%3)*0x010101;
   other[i]=(200-v)*0x010101;
 }
 assert matcher.offer("original",picture)==null;
 assert matcher.offer("different",other)==null;
 assert matcher.offer("flat",new int[64])==null;
 assert "original".equals(matcher.offer("edit",lighter));
 assert matcher.offer("new",picture)==null;
 assert "new".equals(matcher.offer("copy",picture));
 Decisions<Integer> state=new Decisions<>();
 java.util.List<Integer> batch=java.util.Arrays.asList(4,8);
 state.change(batch,Decisions.KEEP,"");
 assert state.protectedItem(4)&&state.protectedItem(8);
 state.change(java.util.Collections.singleton(8),Decisions.MOVE,"DCIM/Trips/");
 assert !state.protectedItem(8)&&state.protectedItem(4);
 state.undo();
 assert state.protectedItem(8);
 state.change(batch,Decisions.STAR,"");
 assert state.protectedItem(4)&&state.kind(8)==Decisions.STAR;
 state.change(batch,-1,"");
 assert state.entries.isEmpty();
 state.undo();assert state.kind(4)==Decisions.STAR;
 state.clear();state.undo();assert state.entries.isEmpty();
 for(String bad:new String[]{"","..","../Pictures","DCIM/test"," hidden","A:B","a.","a\\b"})
   assert !Decisions.validFolder(bad);
 assert Decisions.validFolder("Trips 2026");
 assert Decisions.compatible(true,"DCIM/Trips/");
 assert Decisions.compatible(false,"Pictures/");
 assert !Decisions.compatible(true,"Pictures/");
 assert !Decisions.compatible(false,"Movies/");
 assert !Decisions.compatible(false,"Pictures/../secret/");
 assert Logic.skip(1000,-30000,300000)==0;
 assert Logic.skip(30000,30000,45000)==45000;
 assert Logic.skip(Integer.MAX_VALUE-1,10000,Integer.MAX_VALUE)==Integer.MAX_VALUE;
 assert Logic.skip(11000,-10000,20000)==1000;
 assert Logic.validRange(250,750,1000)&&!Logic.validRange(500,999,1000)&&!Logic.validRange(0,1500,1000);
 System.out.println("Passed");
 }
 static java.io.InputStream stream(byte[] bytes){return new java.io.ByteArrayInputStream(bytes);
 }
}

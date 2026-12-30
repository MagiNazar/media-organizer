package app.nazar.media.preview;
import android.app.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.*;
import java.util.*;
import static app.nazar.media.preview.Main.*;
import static app.nazar.media.preview.Decisions.*;
import static app.nazar.media.preview.Logic.size;

final class Review {
 final Main a;
 final Set<Integer> omitted=new HashSet<>();
 final Set<Item> skipped=new HashSet<>();
 final ArrayList<Item> batch=new ArrayList<>();
 final ArrayDeque<Item> todo=new ArrayDeque<>();
 boolean finished,filing,sweeping;
 int group=-1,applied,failed,offset;
 static final int PAGE=25;
 Review(Main a){this.a=a;}
 void show(){
   LinearLayout root=a.box(false);a.show(root);
   root.addView(a.label("Review session",24,WHITE));
   LinearLayout body=a.scroll(root);
   body.addView(a.label("Confirm whole groups below, or tap a group to inspect files. Unchecked choices are dropped at finish. Later and session-only Keeps expire on finish.",14,MUTE));
   long bytes=0;int count=0;
   for(int k:new int[]{TRASH,STAR,MOVE,COPY,KEEP,LATER}){
     ArrayList<Item> items=new ArrayList<>();
     for(Item x:a.plan.entries.keySet())if(a.plan.kind(x)==k){
       items.add(x);if(included(x)){count++;if(k==TRASH)bytes+=x.bytes;}
     }
     if(items.isEmpty())continue;
     int kind=k;LinearLayout row=a.box(true);body.addView(row);
     CheckBox cb=new CheckBox(a);cb.setContentDescription("Include "+names[k]);cb.setChecked(!omitted.contains(k));
     cb.setOnClickListener(v->{if(!omitted.remove(kind))omitted.add(kind);show();});row.addView(cb);
     a.flex(row,a.btn(names[k]+"  ·  "+items.size()+(group==k?"  ▴":"  ▾"),()->{group=group==kind?-1:kind;offset=0;show();}));
     if(group==k){
       offset=Math.min(offset,((items.size()-1)/PAGE)*PAGE);
       int limit=Math.min(items.size(),offset+PAGE);
       if(items.size()>PAGE){
         LinearLayout pages=a.box(true);body.addView(pages);
         if(offset>0)pages.addView(a.btn("Previous",()->{offset-=PAGE;show();}));
         a.flex(pages,a.label((offset+1)+"–"+limit+" of "+items.size(),14,WHITE));
         if(limit<items.size())pages.addView(a.btn("Next",()->{offset+=PAGE;show();}));
       }
       for(Item x:items.subList(offset,limit)){
       LinearLayout file=a.box(true);body.addView(file);CheckBox box=new CheckBox(a);
       box.setContentDescription("Include "+x.name);box.setChecked(included(x));box.setEnabled(!omitted.contains(k));
       box.setOnClickListener(v->{if(!skipped.remove(x))skipped.add(x);show();});file.addView(box);
       ImageView thumb=new ImageView(a);thumb.setContentDescription("Preview "+x.name);
       thumb.setOnClickListener(v->a.preview(x));file.addView(thumb,a.dp(56),a.dp(56));a.image(x,thumb,a.dp(72));
       a.flex(file,a.btn(x.name+" · "+size(x.bytes)+"\n"+x.path+"  "+a.plan.entries.get(x).path,()->a.preview(x)));
       file.addView(a.btn("Edit",()->a.choices(Collections.singletonList(x))));
       }
     }
   }
   body.addView(a.label(count+" selected  ·  "+size(bytes)+" queued for Trash",16,WHITE));
   body.addView(a.label("Trash may still use storage. Copies use additional space. Android may rename conflicts. No overwrite requested.",14,MUTE));
   body.addView(a.btn("Return to organizing",()->a.navigate(0)));
   root.addView(a.primary(count==0?"Finish without changes":"Confirm selected changes",this::confirm));
   root.addView(a.btn("Discard pending changes and exit",()->new AlertDialog.Builder(a).setMessage("Leave without applying pending choices?").setPositiveButton("Exit",(d,i)->quit()).setNegativeButton("Cancel",null).show()));
 }
 boolean included(Item x){return !skipped.contains(x)&&!omitted.contains(a.plan.kind(x));}
 void confirm(){
   todo.clear();int[] totals=new int[6];Set<String> targets=new HashSet<>();
   for(Item x:a.all)targets.add((x.path+x.name).toLowerCase(Locale.ROOT));
   int conflicts=0;
   for(int k:new int[]{KEEP,LATER,STAR,COPY,MOVE,TRASH})for(Item x:a.plan.entries.keySet())if(a.plan.kind(x)==k&&included(x)){
     if(k==TRASH&&a.locked(x))continue;
     if(k==MOVE||k==COPY){
       String path=a.plan.entries.get(x).path;
       if(!targets.add((path+x.name).toLowerCase(Locale.ROOT))){conflicts++;continue;}
     }
     totals[k]++;todo.add(x);
   }
   StringBuilder msg=new StringBuilder();
   for(int i=0;i<6;i++)if(totals[i]>0)msg.append(names[i]).append("  ·  ").append(totals[i]).append("\n");
   if(conflicts>0)msg.append(conflicts+" name conflicts will be skipped. Go back to change destinations.\n");
   msg.append("Unchecked choices will be dropped. Gallery changes persist. Android may request separate approvals.");
   final int collisions=conflicts;
   new AlertDialog.Builder(a).setTitle("Finish session?").setMessage(msg).setNegativeButton("Back",null)
    .setPositiveButton("Continue",(d,i)->{failed=collisions;a.external=true;a.nav.setEnabled(false);a.nav.setVisibility(8);next();})
    .setOnDismissListener(d->{if(!a.external)todo.clear();}).show();
 }
 void next(){
   while(!todo.isEmpty()&&(a.plan.kind(todo.peek())==KEEP||a.plan.kind(todo.peek())==LATER)){
     Item x=todo.remove();if(a.plan.kind(x)==KEEP&&a.remember)a.keeps.add(x.key);if(a.plan.kind(x)==KEEP)filing=true;applied++;
   }
   a.persist();
   if(todo.isEmpty()){
     finished=true;a.external=false;a.plan.clear();a.chosen.clear();a.all.clear();a.shown.clear();batch.clear();skipped.clear();LinearLayout done=a.box(false);a.show(done);
     LinearLayout result=a.scroll(done);
     if(filing||sweeping)result.addView(new FinishArt(a,filing,sweeping),-1,a.dp(170));
     result.addView(a.label("Session complete",26,WHITE));
     result.addView(a.label(applied+" confirmed  ·  "+failed+" skipped, canceled or failed",16,MUTE));
     result.addView(a.label("Check your gallery before emptying Trash. Session-only choices clear on exit.",14,MUTE));
     done.addView(a.primary("Finish",this::quit));return;
   }
   int kind=a.plan.kind(todo.peek());batch.clear();
   while(!todo.isEmpty()&&a.plan.kind(todo.peek())==kind&&batch.size()<100)batch.add(todo.remove());
   a.show(a.label("Applying "+names[kind]+"…",18,WHITE));
   if(kind==COPY){files();return;}
   ArrayList<Uri> ids=new ArrayList<>();for(Item x:batch)ids.add(x.uri);
   try{
     PendingIntent request=kind==STAR?MediaStore.createFavoriteRequest(a.getContentResolver(),ids,true):
       kind==MOVE?MediaStore.createWriteRequest(a.getContentResolver(),ids):
       MediaStore.createTrashRequest(a.getContentResolver(),ids,true);
     a.startIntentSenderForResult(request.getIntentSender(),100+kind,null,0,0,0);
   }catch(Exception e){failed+=batch.size();a.frame.post(this::next);}
 }
 void result(int code,boolean ok){
   if(code<100||!a.external||batch.isEmpty())return;
   if(ok&&code==100+MOVE){files();return;}
   if(ok){
     applied+=batch.size();
     if(code==100+TRASH)sweeping=true;
     if(code==100+STAR)filing=true;
   }else failed+=batch.size();
   next();
 }
 void files(){
   a.worker.execute(()->{
     ArrayList<String> paths=new ArrayList<>();
     for(Item x:batch){
       Choice c=a.plan.entries.get(x);
       if(Folders.apply(a,x,c))paths.add(c.path);
     }
     a.runOnUiThread(()->{
       if(a.isDestroyed())return;
       if(!paths.isEmpty())filing=true;applied+=paths.size();failed+=batch.size()-paths.size();
       for(String p:paths){a.recent.remove(p);ArrayList<String> old=new ArrayList<>(a.recent);a.recent.clear();a.recent.add(p);a.recent.addAll(old);}
       next();
     });
   });
 }
 void quit(){a.reset();a.finishAndRemoveTask();}
}

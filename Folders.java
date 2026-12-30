package app.nazar.media.preview;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import static app.nazar.media.preview.Main.*;
import static app.nazar.media.preview.Decisions.*;

final class Folders {
 static void create(Main a){
   LinearLayout panel=a.box(false);panel.setPadding(a.dp(20),0,a.dp(20),0);
   String[] roots={"DCIM/","Pictures/","Movies/"};
   Spinner parents=new Spinner(a);
   parents.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,
     new String[]{"DCIM  ·  Photos and videos","Pictures  ·  Photos","Movies  ·  Videos"}));
   panel.addView(parents);
   EditText name=new EditText(a);name.setSingleLine();name.setHint("Folder name");panel.addView(name);
   TextView help=new TextView(a);
   help.setText("Creates an empty folder now. Find it under Move or Copy. If Android blocks empty folders, you can set it up for the first transfer instead.");
   panel.addView(help);
   AlertDialog dlg=new AlertDialog.Builder(a).setTitle("Create folder").setView(panel)
     .setPositiveButton("Create",null).setNegativeButton("Cancel",null).show();
   dlg.getButton(-1).setOnClickListener(v->{
     String leaf=name.getText().toString();
     if(!validFolder(leaf)||leaf.contains("..")){name.setError("Use 1–80 characters without slashes, double dots or outer spaces.");return;}
     String path=roots[parents.getSelectedItemPosition()]+leaf+"/";
     File target=new File(android.os.Environment.getExternalStorageDirectory(),path);
     dlg.getButton(-1).setEnabled(false);
     a.worker.execute(()->{
       boolean made=false,exists=false;
       try{made=target.mkdirs();exists=target.isDirectory();}catch(SecurityException ignored){}
       final boolean created=made,ready=made||exists;
       a.runOnUiThread(()->{
         if(!dlg.isShowing()||a.isDestroyed())return;
         dlg.dismiss();
         if(ready)register(a,path,created?"Folder created":"Existing folder ready");
         else new AlertDialog.Builder(a).setTitle("Folder not created")
           .setMessage("Use "+path+" as a destination? Android will try creating it when you confirm a move or copy.")
           .setPositiveButton("Add destination",(d,i)->register(a,path,"Destination ready for first transfer"))
           .setNegativeButton("Cancel",null).show();
       });
     });
   });
 }
 static void register(Main a,String path,String message){
   a.pins.add(path);a.persist();
   a.note(message+" · "+path+"\nPinned for "+(a.saveFolders?"future sessions":"this session")+" in Move and Copy.");
 }
 static void pick(Main a, Collection<Item> items, Consumer<String> accept){
   LinkedHashSet<String> dirs=new LinkedHashSet<>(a.pins);
   dirs.addAll(a.recent);dirs.addAll(Arrays.asList("Pictures/","Movies/","DCIM/"));
   for(Item x:a.all)dirs.add(x.path);
   boolean video=items.stream().anyMatch(x->x.video),photo=items.stream().anyMatch(x->!x.video);
   dirs.removeIf(p->video&&!compatible(true,p)||photo&&!compatible(false,p)||p.contains("../"));
   ArrayList<String> paths=new ArrayList<>(dirs);
   String[] labels=paths.stream().map(p->(a.pins.contains(p)?"★ ":a.recent.contains(p)?"Recent · ":"")+p).toArray(String[]::new);
   new AlertDialog.Builder(a).setTitle("Choose parent or destination").setItems(labels,(d,i)->{
     String path=paths.get(i);
     new AlertDialog.Builder(a).setTitle(path).setItems(new String[]{"Use this folder","Create subfolder on apply",a.pins.contains(path)?"Unpin":"Pin"},(dlg,j)->{
       if(j==0)accept.accept(path);
       if(j==2){if(!a.pins.remove(path))a.pins.add(path);a.persist();pick(a,items,accept);}
       if(j==1){
         EditText input=new EditText(a);input.setSingleLine();
         new AlertDialog.Builder(a).setTitle("New folder under "+path).setView(input).setPositiveButton("Use",(dialog,k)->{
           String name=input.getText().toString();
           if(validFolder(name))accept.accept(path+name+"/");else a.note("Choose a simple folder name without slashes or dots at the start.");
         }).setNegativeButton("Cancel",null).show();
       }
     }).show();
   }).show();
 }
 static boolean apply(Main a,Item x,Choice choice){
   String path=choice.path;
   if(!compatible(x.video,path)||path.contains("../"))return false;
   ContentResolver resolver=a.getContentResolver();
   ContentValues values=new ContentValues();values.put("relative_path",path);
   Uri copy=null;
   try{
     if(choice.kind==MOVE)return !x.path.equals(path)&&resolver.update(x.uri,values,null,null)==1;
     Uri base=x.video?MediaStore.Video.Media.getContentUri("external_primary"):MediaStore.Images.Media.getContentUri("external_primary");
     values.put("_display_name",x.name);values.put("mime_type",x.mime);values.put("is_pending",1);
     copy=resolver.insert(base,values);if(copy==null)return false;
     long n=0;
     try(InputStream in=resolver.openInputStream(x.uri);OutputStream out=resolver.openOutputStream(copy)){
       byte[] data=new byte[65536];int read;
       while((read=in.read(data))!=-1){if(Thread.currentThread().isInterrupted())throw new IOException();out.write(data,0,read);n+=read;}
     }
     if(n==0||n!=x.bytes)return false;
     values.clear();values.put("is_pending",0);
     if(resolver.update(copy,values,null,null)!=1)return false;
     copy=null;return true;
   }catch(Exception e){return false;}
   finally{if(copy!=null)try{resolver.delete(copy,"is_pending=1",null);}catch(Exception ignored){}}
 }
}

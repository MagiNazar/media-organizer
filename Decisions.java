package app.nazar.media.preview;
import java.util.*;

final class Decisions<T> {
    static final int KEEP=0, TRASH=1, STAR=2, LATER=3, MOVE=4, COPY=5;
    static final String[] names={"Protected","Discard","Favorites","Later","Move","Copy"};
    static class Choice {
        final int kind;
        final String path;
        Choice(int kind,String path){this.kind=kind;this.path=path;}
        public String toString(){return names[kind]+(path.isEmpty()?"":" → "+path);}
    }
    final LinkedHashMap<T,Choice> entries=new LinkedHashMap<>();
    final ArrayDeque<Map<T,Choice>> history=new ArrayDeque<>();
    int kind(T item){Choice c=entries.get(item);return c==null?-1:c.kind;}
    boolean protectedItem(T item){return kind(item)==KEEP||kind(item)==STAR;}
    void change(Collection<T> items,int action,String folder){
        Map<T,Choice> before=new LinkedHashMap<>();
        for(T item:items){
            before.put(item,entries.get(item));
            if(action<0)entries.remove(item);
            else entries.put(item,new Choice(action,folder));
        }
        history.push(before);
        if(history.size()>200)history.removeLast();
    }
    void undo(){
        if(history.isEmpty())return;
        history.pop().forEach((item,choice)->{if(choice==null)entries.remove(item);else entries.put(item,choice);});
    }
    void clear(){history.clear();entries.clear();}
    static boolean validFolder(String s){
        return !s.isEmpty()&&s.length()<=80&&!s.startsWith(".")&&!s.endsWith(".")&&s.equals(s.trim())
            && s.chars().noneMatch(c->c<32||"\\/:*?\"<>|".indexOf(c)>=0);
    }
    static boolean compatible(boolean video,String folder){
        if(folder.contains("..")||!folder.endsWith("/")||folder.contains("\\"))return false;
        return folder.startsWith(video?"Movies/":"Pictures/")||folder.startsWith("DCIM/");
    }
}

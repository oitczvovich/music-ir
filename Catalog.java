package local.music.irtest;
import java.util.*;
final class Catalog {
 static final class Queue {
  final LinkedHashMap<String,Track> items=new LinkedHashMap<>();
  boolean add(Track t){
   if(size()>=30||items.containsKey(t.token))return false;
   items.put(t.token,t);return true;
  }
  boolean remove(String token){return items.remove(token)!=null;}
  int size(){return items.size();}
  Track take(){return items.isEmpty()?null:items.remove(items.keySet().iterator().next());}
  void clear(){items.clear();}
  String view(){
   StringBuilder b=new StringBuilder("Q");
   for(Track t:items.values())b.append('\n').append(t.token).append('\t').append(t.name);
   return b.toString();
  }
 }
 // Select the first playable entry returned by the receiver, not a guessed media ID.
 static String first(String page){
  String[] rows=page.split("\n",3);
  if(rows.length<2||!rows[0].matches("L\\t[1-9][0-9]*\\t0"))return null;
  int end=rows[1].indexOf('\t');return end>0?rows[1].substring(0,end):null;
 }
 // MediaSession dispatch is asynchronous. Do not wait for AIMP's own end event.
 static final long LEAD_MS=220;
 static boolean due(long remaining){return remaining>=0&&remaining<=LEAD_MS;}
 static long delay(long remaining){return remaining<0?1000:Math.min(1000,Math.max(10,remaining-LEAD_MS));}
 static final int PAGE=20;
 static String norm(String text){return text.toLowerCase(Locale.ROOT).replace('ё','е').trim();}
 static class Track {
  final String list,id,name,search,token;
  Track(String list,String id,String name,String token){
   this.list=list;this.id=id;this.name=name;this.token=token;search=norm(name);
  }
 }
 final Map<String,String> titles=new LinkedHashMap<>();
 final Map<String,Track> rows=new LinkedHashMap<>();
 final Map<String,Track> tokens=new HashMap<>();
 final String version=UUID.randomUUID().toString()+":";
 int seq;
 void list(String id,String title){titles.put(id,title);}
 void track(String list,String id,String name){
  Track t=new Track(list,id,name,version+(seq++));Track old=rows.put(id,t);
  if(old!=null)tokens.remove(old.token);tokens.put(t.token,t);
 }
 Track get(String token){return tokens.get(token);}
 String page(String list,String query,int offset){
  String[] words=norm(query).split("\\s+");int matches=0;
  StringBuilder buf=new StringBuilder();
  outer:for(Track t:rows.values()){
   if(!list.equals("*")&&!t.list.equals(list))continue;
   for(String word:words)if(!t.search.contains(word))continue outer;
   if(matches++<offset||matches>offset+PAGE)continue;
   buf.append('\n').append(t.token).append('\t').append(t.name);
   if(list.equals("*"))buf.append("  ·  ").append(titles.get(t.list));
  }
  return "L\t"+matches+"\t"+offset+buf;
 }
}

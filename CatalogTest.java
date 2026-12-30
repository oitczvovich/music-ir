package local.music.irtest;
import java.util.*;
public class CatalogTest {
 public static void main(String[] args){
  Catalog c=new Catalog();c.list("playlist/one","Рок");c.list("playlist/two","Джаз");
  for(int i=0;i<42;i++)c.track("playlist/one","id"+i,"ДДТ - Всё "+i);
  c.track("playlist/two","other","Тест");
  assert c.page("*", "все ддт",0).startsWith("L\t42\t0");
  assert c.page("playlist/two","ддт",0).startsWith("L\t0");
  assert c.page("playlist/one","",40).contains("Всё 41");
  assert !c.page("playlist/one","",40).contains("Всё 39");
  assert c.page("*","",0).length()<20000;
  assert c.get("id0")==null;
  String token=c.page("*","ддт",0).split("\n")[1].split("\t")[0];
  assert c.get(token).id.equals("id0");
  c.track("playlist/one","id0","Другая запись");assert c.get(token)==null;
  assert c.get(Catalog.first(c.page("playlist/two","",0))).id.equals("other");
  assert c.get(Catalog.first(c.page("playlist/one","",0))).id.equals("id0");
  assert Catalog.first(c.page("missing","",0))==null;
  assert Catalog.first(c.page("playlist/one","",20))==null;
  assert Catalog.first("Нет сеанса")==null;
  Catalog.Queue q=new Catalog.Queue();
  Catalog.Track first=c.rows.get("id1"),second=c.rows.get("other");
  assert q.add(first)&&q.add(second)&&!q.add(first);
  assert q.take()==first && q.size()==1;
  assert !q.remove(first.token)&&q.remove(second.token)&&q.take()==null;
  assert q.add(first);q.clear();assert q.size()==0;
  // The receiver must request the track *before* AIMP advances, even on a late tick.
  for(int jitter:new int[]{0,5,15,50,80,120}){
   long left=1000;
   for(int step=0;step<20&&left>0&&!Catalog.due(left);step++)left-=Catalog.delay(left)+jitter;
   assert left>0&&left<=250:"missed handoff by "+(-left)+" ms";
  }
  assert !Catalog.due(-1)&&!Catalog.due(500)&&Catalog.due(0);
  assert Catalog.delay(-1)==1000;
  System.out.println("Queue handoff before native advance OK");
  System.out.println("Catalog search, scope, pagination, stale selection OK");
 }
}

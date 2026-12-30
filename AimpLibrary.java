package local.music.irtest;
import android.content.*;
import android.media.*;
import android.media.browse.MediaBrowser;
import android.media.session.*;
import android.os.*;
import java.util.*;

// Browser callbacks and queue operations run on the receiver's main looper.
final class AimpLibrary {
 final Handler main=new Handler(Looper.getMainLooper());
 final Catalog.Queue queue=new Catalog.Queue();
 final Context context;
 MediaBrowser browser;
 Catalog catalog=new Catalog();
 final Set<String> waiting=new HashSet<>();
 String error="";
 boolean ready;
 MediaController player;
 String anchor="";
 long remaining=-1;
 AimpLibrary(Context c){context=c;}
 void close(){
  main.removeCallbacksAndMessages(null);queue.clear();player=null;
  if(browser!=null)browser.disconnect();browser=null;ready=false;
 }
 void load(){
  if(browser!=null)browser.disconnect();
  catalog=new Catalog();waiting.clear();ready=false;error="";
  MediaBrowser.ConnectionCallback connection=new MediaBrowser.ConnectionCallback(){
   public void onConnected(){subscribe(browser.getRoot(),true);}
   public void onConnectionFailed(){error="Нет доступа к каталогу AIMP";}
   public void onConnectionSuspended(){error="AIMP отключён";ready=false;cancel();}
  };
  browser=new MediaBrowser(context,new ComponentName("com.aimp.player","com.aimp.player.service.AppService"),connection,null);
  browser.connect();
 }
 static String label(MediaBrowser.MediaItem item){
  MediaDescription d=item.getDescription();String name=PlayerService.clean(d.getTitle());
  if(d.getSubtitle()!=null)name+=" — "+PlayerService.clean(d.getSubtitle());
  return name.substring(0,Math.min(260,name.length()));
 }
 void subscribe(String id,boolean root){
  waiting.add(id);Catalog snapshot=catalog;
  browser.subscribe(id,new MediaBrowser.SubscriptionCallback(){
   public void onError(String k){if(snapshot==catalog){waiting.remove(k);error="Не удалось прочитать список. Обнови каталог";}}
   public void onChildrenLoaded(String k,List<MediaBrowser.MediaItem> items){
    if(snapshot!=catalog)return;
    if(!waiting.remove(k)){
     if(root){return;}
     // AIMP uses positional IDs. Invalidate changed tracks, never replay a stale index.
     Set<String> present=new HashSet<>();for(MediaBrowser.MediaItem item:items)present.add(item.getMediaId());
     Iterator<Catalog.Track> it=catalog.rows.values().iterator();
     while(it.hasNext()){Catalog.Track t=it.next();if(t.list.equals(k)&&!present.contains(t.id)){it.remove();catalog.tokens.remove(t.token);}}
    }
    for(MediaBrowser.MediaItem item:items){
     String media=item.getMediaId();if(media==null||media.length()>150)continue;
     if(root&&item.isBrowsable()&&media.startsWith("playlist/")){
      catalog.list(media,label(item));subscribe(media,false);
     }else if(!root&&item.isPlayable()&&media.startsWith("playlist:track/")){
      Catalog.Track old=catalog.rows.get(media);String title=label(item);
      if(old==null||!old.name.equals(title))catalog.track(k,media,title);
     }
    }
    ready=waiting.isEmpty();
    if(ready){
     int hits=0;
     if(!catalog.rows.isEmpty()){
      Catalog.Track sample=catalog.rows.values().iterator().next();
      String page=catalog.page(sample.list,sample.name,0);
      if(page.contains("\n"+sample.token+"\t"))hits=1;
     }
     android.util.Log.i("MusicIR","AIMP lists="+catalog.titles.size()+" tracks="+catalog.rows.size()+" lookup="+hits);
    }
   }
  });
 }
 static PlaybackState.CustomAction shuffle(PlaybackState s){
  for(PlaybackState.CustomAction a:s.getCustomActions())if("com.aimp.service.action.toggleShuffleMode".equals(a.getAction()))return a;
  return null;
 }
 static String shuffleLabel(PlaybackState s){
  PlaybackState.CustomAction a=shuffle(s);if(a==null)return "";
  String n=a.getName().toString();return n.equalsIgnoreCase("Shuffled")||n.equalsIgnoreCase("Shuffle On")?"Вразброс":
   n.equalsIgnoreCase("Shuffle Off")||n.equalsIgnoreCase("Ordered")||n.equalsIgnoreCase("Sequential")||n.equalsIgnoreCase("Not Shuffled")?"По порядку":n;
 }
 String handle(MediaController c,PlaybackState state,int cmd,String arg){
  if(cmd==15){
   PlaybackState.CustomAction a=shuffle(state);if(a==null)return "Shuffle недоступен";
   c.getTransportControls().sendCustomAction(a,null);return "Режим воспроизведения запрошен";
  }
  if(cmd==12)return queue.view();
  if(cmd==13){queue.remove(arg);if(queue.size()==0)cancel();return queue.view();}
  if(cmd==14){cancel();return queue.view();}
  if(cmd==16){if(queue.size()>0)return "Сначала заверши очередь";load();return "Каталог обновляется";}
  if(browser==null)load();
  if(!error.isEmpty())return error;
  if(!ready)return "Загружаю плейлисты. Повтори через несколько секунд";
  if(cmd==8){
   StringBuilder b=new StringBuilder("P");for(Map.Entry<String,String> e:catalog.titles.entrySet()){
    if(b.length()>19000)break;b.append('\n').append(e.getKey()).append('\t').append(e.getValue());
   }return b.toString();
  }
  if(cmd==9){
   String[] fields=arg.split("\t",3);if(fields.length!=3||fields[2].length()>100)return "Проверь запрос";
   int offset=Integer.parseInt(fields[1]);if(offset<0||offset>1000000)return "Нет страницы";
   return catalog.page(fields[0],fields[2],offset);
  }
  Catalog.Track t=catalog.get(arg);
  if(t==null)return "Список изменился. Найди трек ещё раз";
  if((state.getActions()&PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)==0)return "AIMP не поддерживает выбор трека";
  if(cmd==10){cancel();c.getTransportControls().playFromMediaId(t.id,null);return "Запуск · "+t.name;}
  if(cmd==11){
   if(!queue.add(t))return "Уже в очереди или очередь заполнена";
   if(queue.size()==1){player=c;anchor=identity(c);remaining=-1;main.post(check);}
   return "В очереди · "+queue.size();
  }
  return "Недоступно";
 }
 String identity(MediaController c){
  MediaMetadata m=c.getMetadata();return m==null?"":String.valueOf(m.getDescription());
 }
 void cancel(){main.removeCallbacks(check);queue.clear();player=null;remaining=-1;anchor="";}
 boolean next(MediaController c){
  if(player==null||!c.getSessionToken().equals(player.getSessionToken()))return false;
  main.removeCallbacks(check);
  Catalog.Track t=queue.take();
  if(t==null||catalog.get(t.token)!=t){cancel();return false;}
  player.getTransportControls().playFromMediaId(t.id,null);
  remaining=-1;anchor="";
  if(queue.size()>0)main.postDelayed(check,900);else cancel();return true;
 }
 // A separate FIFO; do not insert tracks into the user's AIMP playlists.
 final Runnable check=new Runnable(){public void run(){
  if(player==null||queue.size()==0)return;
  try{
   PlaybackState s=player.getPlaybackState();MediaMetadata m=player.getMetadata();
   if(s==null||m==null||s.getState()==PlaybackState.STATE_ERROR){cancel();return;}
   if(s.getState()!=PlaybackState.STATE_PLAYING){remaining=-1;main.postDelayed(this,1000);return;}
   long duration=m.getLong(MediaMetadata.METADATA_KEY_DURATION);
   float speed=s.getPlaybackSpeed();
   long pos=RemotePolicy.position(s.getPosition(),s.getLastPositionUpdateTime(),speed,SystemClock.elapsedRealtime(),duration);
   String now=String.valueOf(m.getDescription());
   boolean changed=!anchor.isEmpty()&&!anchor.equals(now);
   if(changed&&remaining>=0&&remaining<2500){
    android.util.Log.i("MusicIR","Queue fallback after native change; previous remainingMs="+remaining);
    next(player);return;
   }
   anchor=now;remaining=duration>0&&pos>=0&&speed>0?(long)((duration-pos)/speed):-1;
   if(!changed&&Catalog.due(remaining)){
    android.util.Log.i("MusicIR","Queue dispatch remainingMs="+remaining);
    next(player);return;
   }
   main.postDelayed(this,Catalog.delay(remaining));
  }catch(RuntimeException e){cancel();}
 }};
}

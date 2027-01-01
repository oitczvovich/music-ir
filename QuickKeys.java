package local.music.irtest;
import java.io.*;
final class QuickKeys {
 static final int REFRESH=21;
 static boolean shouldRefresh(boolean enabled,boolean screenOn,boolean panelOpen){return enabled&&screenOn&&!panelOpen;}
 static long refreshDelay(boolean ok){return ok?4000:12000;}
 static void afterPoll(boolean allowed,java.util.function.BooleanSupplier throughPanel,Runnable standalone,Runnable cancel){
  if(!allowed)cancel.run();else if(!throughPanel.getAsBoolean())standalone.run();
 }
 static boolean sameFavorite(String shownKey,String shownPeer,int shownMode,String currentKey,String currentPeer,int currentMode){
  return shownKey!=null&&!shownKey.isEmpty()&&shownKey.equals(currentKey)
      &&shownPeer!=null&&shownPeer.equals(currentPeer)&&shownMode==currentMode;
 }
 enum FavoriteRoute { WAIT, SEND, DROP }
 static FavoriteRoute panelFavorite(String shownKey,String shownPeer,int shownMode,String currentKey,String currentPeer,int currentMode){
  if(currentKey.isEmpty()&&sameFavorite(shownKey,shownPeer,shownMode,shownKey,currentPeer,currentMode))return FavoriteRoute.WAIT;
  return resolveFavorite(shownKey,shownPeer,shownMode,currentKey,currentPeer,currentMode,true);
 }
 static FavoriteRoute resolveFavorite(String shownKey,String shownPeer,int shownMode,String currentKey,String currentPeer,int currentMode,boolean canAdd){
  return canAdd&&sameFavorite(shownKey,shownPeer,shownMode,currentKey,currentPeer,currentMode)?FavoriteRoute.SEND:FavoriteRoute.DROP;
 }
 static int command(String action){
  if("prev".equals(action))return 1;
  if("toggle".equals(action))return 2;
  if("next".equals(action))return 3;
  if("favorite".equals(action))return 7;
  if("refresh".equals(action))return REFRESH;
  if("fiio_down".equals(action))return 5;
  if("fiio_up".equals(action))return 6;
  return "down".equals(action)?-1:"up".equals(action)?-2:"mute".equals(action)?-3:0;
 }
 static void send(DataOutputStream out,int mode,int cmd)throws IOException{
  if(mode<0||mode>2||(cmd!=1&&cmd!=2&&cmd!=3&&RemotePolicy.volumeDirection(cmd)==0))throw new IllegalArgumentException();
  out.writeInt(RemotePolicy.ART_MAGIC);out.writeByte(mode);out.writeByte(cmd);out.flush();
 }
 static void sendFavorite(DataOutputStream out,int mode,String key)throws IOException{
  if(mode<0||mode>2||key.isEmpty()||key.length()>1024)throw new IllegalArgumentException();
  out.writeInt(RemotePolicy.ART_MAGIC);out.writeByte(mode);out.writeByte(7);out.writeUTF(key);out.flush();
 }
 static String trackKey(String reply){
  String[] fields=reply.split("\t",7);
  return fields.length==7&&"S".equals(fields[0])?fields[5]:"";
 }
 static int favorite(String reply){
  String[] fields=reply.split("\t",7);
  if(fields.length!=7||!"S".equals(fields[0])||fields[5].isEmpty())return 0;
  return "1".equals(fields[4])?1:"2".equals(fields[4])?2:0;
 }
 static String title(String reply){
  String[] fields=reply.split("\t",7);
  if(fields.length!=7||!"S".equals(fields[0]))return "";
  String key=fields[5].split("\n",2)[0];int split=key.indexOf(':',2);
  if(split<0)return "";
  String title=key.substring(split+1).trim();return title.substring(0,Math.min(title.length(),160));
 }
 static String artist(String reply){
  String[] fields=reply.split("\t",7);
  if(fields.length!=7||!"S".equals(fields[0]))return "";
  String[] key=fields[5].split("\n",3);
  if(key.length!=3||key[0].indexOf(':',2)<0)return "";
  String value=key[1].trim();return value.substring(0,Math.min(value.length(),160));
 }
 static boolean playing(String reply){
  String[] fields=reply.split("\t",7);
  if(fields.length!=7||!"S".equals(fields[0]))return false;
  try{float speed=Float.parseFloat(fields[3]);return Float.isFinite(speed)&&speed!=0;}
  catch(NumberFormatException e){return false;}
 }
 static int[] down(InputStream stream)throws IOException{return ir(stream,-1);}
 static int[] ir(InputStream stream,int cmd)throws IOException{
  if(cmd!=-1&&cmd!=-2&&cmd!=-3)throw new IllegalArgumentException();
  String prefix=cmd==-1?"down:":cmd==-2?"up:":"mute:";
  try(BufferedReader in=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){
   String line;
   while((line=in.readLine())!=null)if(line.startsWith(prefix)){
    String[] fields=line.substring(prefix.length()).split(" ");int[] data=new int[fields.length];
    for(int i=0;i<fields.length;i++)data[i]=Integer.parseInt(fields[i]);
    return data;
   }
  }
  throw new IOException("No Denon volume signal");
 }
}

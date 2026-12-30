package local.music.irtest;
import java.util.UUID;
final class RemotePolicy {
 static final UUID SERVICE=UUID.fromString("8d414cd8-1c70-4e27-ba13-0df8aeb7a06e");
 static final int MAGIC=0x4d495203;
 static final int ART_MAGIC=0x4d495204,MAX_ART=65536;
 static boolean spin(boolean visible,boolean playing,boolean cover){return visible&&playing&&!cover;}
 static boolean needArt(String key,String cached){return !key.isEmpty()&&!key.equals(cached);}
 static byte[] readArt(java.io.DataInputStream in)throws java.io.IOException{
  int n=in.readInt();if(n<0||n>MAX_ART)throw new java.io.IOException("Bad cover length");
  byte[] bytes=new byte[n];in.readFully(bytes);return bytes;
 }
 static int id(String name){return "com.aimp.player".equals(name)?1:"com.fiio.music".equals(name)?2:0;}
 static int choose(int wanted,int active,int playing){
  if(wanted==1||wanted==2)return (active&wanted)!=0?wanted:0;
  if(wanted!=0)return 0;
  int x=playing!=0?playing:active;
  return x==1||x==2?x:0;
 }
 static boolean accept(String selected,String source,boolean bonded){return bonded&&selected!=null&&!selected.isEmpty()&&selected.equals(source);}
 static long position(long base,long updated,float speed,long now,long duration){
  if(base<0)return -1;
  long p=updated>0?Math.max(0,base+(long)(Math.max(0,now-updated)*(double)speed)):base;
  return duration>0?Math.min(duration,p):p;
 }
 static boolean add(CharSequence name){return "Добавить в избранное".contentEquals(name)||"Add to favorites".equalsIgnoreCase(name.toString());}
 static boolean canSave(String expected,String actual,boolean available){return available&&!expected.isEmpty()&&expected.equals(actual);}
 static boolean valid(int cmd){return (cmd>=0&&cmd<=4)||(cmd>=7&&cmd<=16);}
}

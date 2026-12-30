package local.music.irtest;
import java.io.*;
final class QuickKeys {
 static int command(String action){
  if("prev".equals(action))return 1;
  if("next".equals(action))return 3;
  return "down".equals(action)?-1:0;
 }
 static void send(DataOutputStream out,int mode,int cmd)throws IOException{
  if(mode<0||mode>2||(cmd!=1&&cmd!=3))throw new IllegalArgumentException();
  out.writeInt(RemotePolicy.ART_MAGIC);out.writeByte(mode);out.writeByte(cmd);out.flush();
 }
 static int[] down(InputStream stream)throws IOException{
  try(BufferedReader in=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){
   String line;
   while((line=in.readLine())!=null)if(line.startsWith("down:")){
    String[] fields=line.substring(5).split(" ");int[] data=new int[fields.length];
    for(int i=0;i<fields.length;i++)data[i]=Integer.parseInt(fields[i]);
    return data;
   }
  }
  throw new IOException("No down signal");
 }
}

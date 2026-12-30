package local.music.irtest;
import java.io.*;
public class RemotePolicyTest {
 public static void main(String[] args)throws Exception{
  assert RemotePolicy.choose(0,3,1)==1;
  assert RemotePolicy.choose(0,3,2)==2;
  assert RemotePolicy.choose(0,3,3)==0;
  assert RemotePolicy.choose(0,3,0)==0;
  assert RemotePolicy.choose(1,2,2)==0;
  assert RemotePolicy.choose(2,3,1)==2;
  assert RemotePolicy.id("com.aimp.player")==1 && RemotePolicy.id("com.fiio.music")==2 && RemotePolicy.id("com.android.bluetooth")==0;
  assert RemotePolicy.accept("A","A",true) && !RemotePolicy.accept("A","B",true) && !RemotePolicy.accept("A","A",false);
  for(int n=-1;n<256;n++)assert RemotePolicy.valid(n)==((n>=0 && n<=4)||(n>=7&&n<=16));
  assert !RemotePolicy.valid(5) && !RemotePolicy.valid(6);
  assert RemotePolicy.position(1000,2000,1,4000,5000)==3000;
  assert RemotePolicy.position(1000,2000,0,4000,5000)==1000;
  assert RemotePolicy.position(1000,2000,1,9000,5000)==5000;
  assert RemotePolicy.position(-1,2000,1,4000,5000)==-1;
  assert RemotePolicy.add("Добавить в избранное") && !RemotePolicy.add("Удалить из избранного");
  assert RemotePolicy.canSave("a","a",true) && !RemotePolicy.canSave("a","b",true) && !RemotePolicy.canSave("","",true) && !RemotePolicy.canSave("a","a",false);
  assert RemotePolicy.spin(true,true,false)&&!RemotePolicy.spin(false,true,false)&&!RemotePolicy.spin(true,false,false)&&!RemotePolicy.spin(true,true,true);
  assert !RemotePolicy.needArt("A","A")&&RemotePolicy.needArt("A","B")&&!RemotePolicy.needArt("","");
  for(int n:new int[]{0,5,65536}){
   ByteArrayOutputStream buf=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(buf);
   out.writeInt(n);out.write(new byte[n]);out.writeUTF("next");
   DataInputStream in=new DataInputStream(new ByteArrayInputStream(buf.toByteArray()));
   assert RemotePolicy.readArt(in).length==n&&in.readUTF().equals("next");
  }
  for(int n:new int[]{-1,65537,5}){
   ByteArrayOutputStream buf=new ByteArrayOutputStream();new DataOutputStream(buf).writeInt(n);
   try{RemotePolicy.readArt(new DataInputStream(new ByteArrayInputStream(buf.toByteArray())));throw new AssertionError();}catch(IOException ok){}
  }
  System.out.println("Cover cache, frame bounds and rotation OK");
  System.out.println("Session selection, peer and command checks OK");
 }
}

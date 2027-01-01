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
  java.util.Set<String> phones=RemotePolicy.restore(null,"A");
  assert phones.size()==1&&phones.contains("A");
  for(String id:new String[]{"B","C","D","E"})assert RemotePolicy.allow(phones,id);
  assert !RemotePolicy.allow(phones,"F")&&phones.size()==5;
  assert RemotePolicy.restore(phones,"Z").equals(phones);
  assert RemotePolicy.restore(java.util.Collections.emptySet(),"A").isEmpty();
  RemotePolicy.Connections<String> live=new RemotePolicy.Connections<>(phones);
  for(String id:phones)assert live.open(id,true,id);
  assert !live.open("F",true,"F")&&!live.open("A",true,"dup");
  live.remove("B","B");assert !live.open("B",false,"B");
  assert live.open("B",true,"new");
  java.util.Set<String> subset=new java.util.HashSet<>(phones);subset.remove("B");
  assert live.update(subset).contains("new")&&!live.current("B","new")&&live.size()==4;
  assert !live.open("B",true,"bad");live.update(phones);assert live.open("B",true,"back");
  assert live.shutdown().size()==5;
  assert !live.open("B",true,"again");
  phones.remove("A");assert RemotePolicy.allow(phones,"F");
  assert !new RemotePolicy.Connections<String>(phones).open("A",true,"old");
  System.out.println("Five phones, migration, revoke, duplicate, reconnect and shutdown OK");
  for(int n=-1;n<256;n++)assert RemotePolicy.valid(n)==((n>=0 && n<=16)||n==18||n==19||n==20);
  for(String arg:new String[]{"ON","OFF","RAINBOW","SLOWER","FASTER","PREV","NEXT","TOGGLE"})assert RemotePolicy.lampRequest(20,arg);
  assert RemotePolicy.lampRequest(20,"RESUME");
  assert RemotePolicy.needsLightConsent(20,"Режим выбран. На FiiO: Лампа → Запустить выбранный → Начать");
  assert RemotePolicy.powerAction("TOGGLE",true,false).equals("OFF");
  assert RemotePolicy.powerAction("TOGGLE",false,true).equals("OFF");
  assert RemotePolicy.powerAction("TOGGLE",false,false).equals("ON");
  assert !RemotePolicy.deferPower("OFF",true);
  assert RemotePolicy.deferPower("ON",true);
  assert !RemotePolicy.deferPower("ON",false);
  assert RemotePolicy.needsLightConsent(18,"Режим выбран. На FiiO: Лампа → Запустить выбранный → Начать");
  assert !RemotePolicy.needsLightConsent(18,"Режим FiiO: Басы")&&!RemotePolicy.needsLightConsent(20,"Режим выбран. На FiiO: Лампа");
  assert RemotePolicy.stepScene(-1,false)==0 && RemotePolicy.stepScene(-1,true)==0;
  assert RemotePolicy.stepScene(2,true)==0 && RemotePolicy.stepScene(0,false)==2;
  for(String arg:new String[]{"","rainbow","RAINBOW\n","SPEED 250","AUTO"})assert !RemotePolicy.lampRequest(20,arg);
  assert RemotePolicy.lampMode("FREQUENCY")==LampRhythm.Mode.FREQUENCY;
  assert RemotePolicy.lampMode("frequency")==null && RemotePolicy.lampMode("")==null;
  assert RemotePolicy.lampRequest(18,"FLOW") && !RemotePolicy.lampRequest(18,"FLOW\n");
  assert RemotePolicy.lampRequest(19,"") && !RemotePolicy.lampRequest(19,"FLOW");
  assert RemotePolicy.volumeDirection(5)==-1 && RemotePolicy.volumeDirection(6)==1 && RemotePolicy.volumeDirection(2)==0;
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

package local.music.irtest;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class QuickKeysTest {
 public static void main(String[] args)throws Exception{
  assert QuickKeys.command("prev")==1&&QuickKeys.command("next")==3;
  assert QuickKeys.command("down")==-1;
  for(String key:new String[]{null,"","up","power","mute","stop","play","cdnext","NEXT"})assert QuickKeys.command(key)==0;
  for(int mode=0;mode<=2;mode++)for(int cmd:new int[]{1,3}){
   ByteArrayOutputStream data=new ByteArrayOutputStream();
   QuickKeys.send(new DataOutputStream(data),mode,cmd);
   DataInputStream in=new DataInputStream(new ByteArrayInputStream(data.toByteArray()));
   assert in.readInt()==RemotePolicy.ART_MAGIC&&in.readUnsignedByte()==mode&&in.readUnsignedByte()==cmd&&in.available()==0;
  }
  for(int cmd:new int[]{-1,0,2,4,5,6,7,10})try{QuickKeys.send(new DataOutputStream(new ByteArrayOutputStream()),0,cmd);throw new AssertionError();}catch(IllegalArgumentException ok){}
  try(InputStream stream=Files.newInputStream(Paths.get("assets/signals"))){
   int[] down=QuickKeys.down(stream);assert down.length==100;
   String expected=Files.readAllLines(Paths.get("assets/signals")).stream().filter(x->x.startsWith("down:")).findFirst().get();
   assert Arrays.equals(down,Arrays.stream(expected.substring(5).split(" ")).mapToInt(Integer::parseInt).toArray());
  }
  try{QuickKeys.down(new ByteArrayInputStream("up:1 2".getBytes()));throw new AssertionError();}catch(IOException ok){}
  System.out.println("Lock controls: only previous, next and exact Denon volume-down OK");
 }
}

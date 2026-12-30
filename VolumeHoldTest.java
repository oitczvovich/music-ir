package local.music.irtest;
public class VolumeHoldTest {
 public static void main(String[] args){
  VolumeHold h=new VolumeHold();
  assert !h.start("mute") && !h.start("cd");
  assert h.start("up");assert h.take();h.stop();assert !h.take();
  assert h.start("down");int n=0;while(h.take()){assert ++n<=24;}assert n==24;
  assert h.start("up");n=0;while(h.take()){assert ++n<=8;}assert n==8;
  assert !h.take();System.out.println("Volume hold stop and limits OK");
 }
}

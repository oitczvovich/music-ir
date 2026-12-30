package local.music.irtest;
public class VolumeHoldTest {
 public static void main(String[] args){
  IrGate gate=new IrGate();
  assert gate.waitMs("power",1000)==0;
  assert gate.waitMs("down",1050)==100;
  assert gate.waitMs("down",1200)==0;
  assert gate.waitMs("down",1400)==150;
  assert gate.waitMs("cdplay",1400)==0;
  assert gate.waitMs("power",1600)==600;
  assert gate.waitMs("power",2200)==0;
  assert gate.waitMs("up",2400)==0;
  assert gate.waitMs("up",2600)==150;
  assert gate.waitMs("up",2750)==0;
  assert gate.waitMs("mute",3200)==0;
  assert gate.waitMs("mute",3400)==150;
  VolumeHold h=new VolumeHold();
  assert !h.start("power") && !h.start("mute") && !h.start("cd");
  assert h.start("up");assert h.take();h.stop();assert !h.take();
  assert h.start("down");int n=0;while(h.take()){assert ++n<=24;}assert n==24;
  assert h.start("up");n=0;while(h.take()){assert ++n<=8;}assert n==8;
  assert !h.take();System.out.println("Volume hold stop and limits OK");
 }
}

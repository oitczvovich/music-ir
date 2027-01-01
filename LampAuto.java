package local.music.irtest;

/** Local gating only: never replace or issue a MediaProjection grant. */
final class LampAuto {
  static final class Session {
    private int generation,pending,epoch;
    private boolean live,music;
    synchronized int request(){return pending=++generation;}
    synchronized boolean begin(int ticket){
      if(live||ticket==0||ticket!=pending)return false;
      pending=0;live=music=true;epoch++;return true;
    }
    synchronized void nativeScene(){pending=0;if(music){music=false;epoch++;}}
    synchronized boolean resume(){if(!live)return false;if(!music){music=true;epoch++;}return true;}
    synchronized void end(){pending=0;live=music=false;epoch++;}
    synchronized boolean live(){return live;}
    synchronized int epoch(){return epoch;}
    synchronized boolean emits(int expected){return live&&music&&epoch==expected;}
  }
  enum Action {IDLE, CONNECT, CAPTURE}
  static Action action(boolean active,boolean playing,boolean linked,boolean remembered,boolean retry){
    if(!active||!playing)return Action.IDLE;
    if(linked)return Action.CAPTURE;
    return remembered&&retry?Action.CONNECT:Action.IDLE;
  }
}
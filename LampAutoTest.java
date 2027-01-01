package local.music.irtest;

public final class LampAutoTest {
  static void check(LampAuto.Action want, boolean active,boolean playing,boolean linked,boolean remembered,boolean retry){
    if(LampAuto.action(active,playing,linked,remembered,retry)!=want)throw new AssertionError(want);
  }
  static void checkState(boolean ok){if(!ok)throw new AssertionError("Session lifecycle");}
  public static void main(String[] args){
    check(LampAuto.Action.IDLE,false,true,true,true,true);
    check(LampAuto.Action.IDLE,true,false,false,true,true);
    check(LampAuto.Action.IDLE,true,true,false,false,true);
    check(LampAuto.Action.IDLE,true,true,false,true,false);
    check(LampAuto.Action.CONNECT,true,true,false,true,true);
    check(LampAuto.Action.CAPTURE,true,true,true,true,false);
    LampAuto.Session session=new LampAuto.Session();
    int stale=session.request();session.nativeScene();checkState(!session.begin(stale));
    int ticket=session.request();checkState(session.begin(ticket));checkState(!session.begin(ticket));
    int music=session.epoch();checkState(session.emits(music));
    session.nativeScene();checkState(session.live()&&!session.emits(music));
    checkState(session.resume());int resumed=session.epoch();checkState(session.emits(resumed)&&!session.emits(music));
    session.end();checkState(!session.live()&&!session.resume()&&!session.emits(resumed));
    System.out.println("LampAutoTest OK");
  }
}

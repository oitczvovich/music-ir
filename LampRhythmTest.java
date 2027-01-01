package local.music.irtest;

public final class LampRhythmTest {
  static short[] tone(double hz,int amp){
    short[] a=new short[3840];
    for(int i=0;i<a.length;i+=2)a[i]=a[i+1]=(short)(amp*Math.sin(i/2*2*Math.PI*hz/48000));
    return a;
  }
  static void need(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  public static void main(String[] args){
    for(LampRhythm.Mode mode:LampRhythm.Mode.values())
      need(LampRhythm.Mode.fromPreference(mode.name())==mode,"stored name restores "+mode);
    need(LampRhythm.Mode.fromPreference(null)==LampRhythm.Mode.FLOW,"missing mode defaults to flow");
    need(LampRhythm.Mode.fromPreference("FUTURE_MODE")==LampRhythm.Mode.FLOW,"unknown mode defaults to flow");
    short[] low=tone(70,17000), mid=tone(900,17000), high=tone(6500,17000), quiet=tone(900,900), silence=new short[3840];
    LampRhythm.Frame a=new LampRhythm().measure(low,low.length);
    LampRhythm.Frame b=new LampRhythm().measure(high,high.length);
    need(a.bass>b.bass*4,"band isolation for bass");
    need(new LampRhythm().measure(mid,mid.length).mid>a.mid*2,"band isolation for mids");
    need(LampRhythm.color(LampRhythm.Mode.LEVEL,new LampRhythm().measure(mid,mid.length))[1]>LampRhythm.color(LampRhythm.Mode.LEVEL,new LampRhythm().measure(quiet,quiet.length))[1],"level brightness");
    need(LampRhythm.color(LampRhythm.Mode.TONE,a)[0]>LampRhythm.color(LampRhythm.Mode.TONE,a)[2],"low is warm");
    need(LampRhythm.color(LampRhythm.Mode.TONE,b)[2]>LampRhythm.color(LampRhythm.Mode.TONE,b)[0],"high is cool");
    LampRhythm rhythm=new LampRhythm();
    need(rhythm.measure(low,low.length).pulse>0.4,"attack triggers pulse");
    for(int i=0;i<80;i++)rhythm.measure(low,low.length);
    need(rhythm.measure(low,low.length).pulse<0.05,"steady level is not a beat");
    need(rhythm.measure(silence,silence.length).level==0,"pause is silent");
    for(LampRhythm.Mode mode:LampRhythm.Mode.values())for(int c:LampRhythm.color(mode,a))need(c>=0&&c<=255,"RGB bounds");
    LampRhythm flow=new LampRhythm();
    int[] first=LampRhythm.color(LampRhythm.Mode.FLOW,flow.measure(mid,mid.length));
    for(int i=0;i<60;i++)flow.measure(mid,mid.length);
    int[] later=LampRhythm.color(LampRhythm.Mode.FLOW,flow.measure(mid,mid.length));
    need(!java.util.Arrays.equals(first,later),"flow changes hue under constant sound");
    need(java.util.Arrays.stream(later).min().getAsInt()<=3,"flow stays saturated, not white");
    need(java.util.Arrays.stream(LampRhythm.color(LampRhythm.Mode.FLOW,flow.measure(silence,silence.length))).max().getAsInt()==0,"flow is dark on silence");
    System.out.println("LampRhythmTest OK");
  }
}

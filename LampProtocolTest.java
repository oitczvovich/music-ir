package local.music.irtest;

/** Sanity checks for lamp packet builders and beat mapping. */
public final class LampProtocolTest{
  static void eq(Object a,Object b,String m){if(!a.equals(b))throw new AssertionError(m+": "+a+" != "+b);}
  public static void main(String[] a){
    byte[] p=LampProtocol.color(255,0x88,0);
    eq(p[0],(byte)0x45,"prefix");eq(p[3],(byte)255,"r");eq(p[4],(byte)0x88,"g");eq(p[5],(byte)0,"b");eq(p.length,14,"len");
    byte[] on=LampProtocol.power(true);eq(on[2],(byte)1,"power on");
    eq(LampProtocol.cl(-5),(byte)0,"clamp low");eq(LampProtocol.cl(300),(byte)255,"clamp high");
    double loud=LampProtocol.bass(new double[]{1,1,1,0,0,0,0,0},8000); // low bins = bass
    double quiet=LampProtocol.bass(new double[]{0,0,0,0,1,1,1,1},8000);
    if(!(loud>quiet))throw new AssertionError("bass ordering");
    int[] c=LampProtocol.beatColor(0.9,null);
    if(!(c[0]>c[2]))throw new AssertionError("hot color");
    int[] base={100,150,200};
    int[] d=LampProtocol.beatColor(0.0,base);
    if(!(d[0]<base[0]))throw new AssertionError("dim base");
    eq(hex(LampProtocol.zenggePower(0x12,true)),"001280000004050b71230fa3","Zengge on");
    eq(hex(LampProtocol.zenggePower(0x100,false)),"000080000004050b71240fa4","Zengge off and sequence wraps");
    eq(hex(LampProtocol.zenggeColor(1,0,255,0)),"00018000000d0e0b3ba13c64640000000000000000","Zengge green");
    byte[] dark=LampProtocol.zenggeColor(2,0,0,0);
    eq(dark[11],(byte)100,"Zengge dark must not switch to white");
    eq(dark[12],(byte)1,"Zengge minimum brightness");
    System.out.println("LampProtocolTest OK");
  }
  static String hex(byte[] data){
    StringBuilder s=new StringBuilder();for(byte b:data)s.append(String.format("%02x",b&255));return s.toString();
  }
}

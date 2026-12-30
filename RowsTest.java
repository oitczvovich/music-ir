package local.music.irtest;
import java.nio.*;
class RowsTest {
 public static void main(String[] args){
 ByteBuffer buf=ByteBuffer.allocate(96*100+3);buf.position(3);
 for(int y=0;y<100;y++)for(int x=0;x<40;x++)buf.put(3+96*y+x*2,(byte)((y/10)%2==0?18:230));
 int[] v=Rows.read(buf,40,100,96,2);
 assert v.length==100 && v[5]==18 && v[13]==230 && buf.position()==3:"bad Y plane";
 assert Rows.edges(v)==9:"missing transitions";
 assert Rows.edges(new int[720])==0;
 ByteBuffer spot=ByteBuffer.allocate(320*100);
 for(int y=0;y<100;y++)for(int x=280;x<304;x++)spot.put(y*320+x,(byte)(y%20<10?180:10));
 assert Rows.edges(Rows.read(spot,320,100,320,1))==9:"off-center LED";
 assert Rows.quality(new int[720])==0;
 assert Rows.quality(v)>Rows.quality(new int[]{10,10,10,220,220,220});
 assert Rows.iso(2000,3188)==3188 && Rows.iso(4000,800)==800 && Rows.iso(30,3188)==800;
 assert Rows.boost(10)>10 && Rows.boost(255)==255 && Rows.boost(0)==0;
 Rows.Flash flash=new Rows.Flash();assert !flash.update(4,1000);assert flash.update(40,1050);assert flash.update(3,1300);assert !flash.update(3,1900);
 assert Rows.captureOK(250000L,3188,3188);
 assert !Rows.captureOK(33333333L,800,3188) && !Rows.captureOK(250000L,800,3188);
 assert !Rows.captureOK(null,3188,3188);
 int[] lone=new int[720];java.util.Arrays.fill(lone,100,310,40);
 assert !Rows.bands(lone);java.util.Arrays.fill(lone,401,455,40);assert Rows.bands(lone);
 assert !Rows.bands(new int[720]);
 if(args.length>0){try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.FileReader(args[0]))){
  int total=0,hit=0;String line;while((line=in.readLine())!=null){if(line.startsWith("#"))continue;
   String[] fields=line.split(",");if(Double.parseDouble(fields[1])!=250000)continue;
   int[] y=new int[fields.length-4];for(int j=0;j<y.length;j++)y[j]=Integer.parseInt(fields[j+4]);
   total++;if(Rows.bands(y))hit++;
  }System.out.println("250 us: "+hit+" / "+total);
 }catch(Exception e){throw new AssertionError(e);}}
 assert Rows.rate(31,0,1000000000L)==30;
 assert Rows.rate(61,0,1000000000L)==60;
 assert Rows.rate(0,0,0)==0;
 System.out.println("Row sampling, stride, levels, transitions OK");
 }
}

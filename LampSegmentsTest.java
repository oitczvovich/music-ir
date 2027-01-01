package local.music.irtest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class LampSegmentsTest {
  static void check(boolean ok){if(!ok)throw new AssertionError();}
  public static void main(String[] args){
    byte[] query=LampSegments.query(4,false);
    check(Arrays.equals(query,new byte[]{0,4,(byte)128,0,0,4,5,10,(byte)129,(byte)138,(byte)139,(byte)150}));
    byte[] frame=LampSegments.paint(9,24,8,16,30);
    check((frame[8]&255)==225&&frame[9]==13&&frame[17]==16);
    check((frame[19]&255)==0&& (frame[20]&255)==255 && (frame[21]&255)==0);
    byte[] state=new byte[27];state[0]=(byte)234;state[1]=(byte)129;state[4]=119;state[5]=9;state[18]=(byte)200;state[23]=1;
    check(LampSegments.ledCount(state)==200);
    byte[] json=("\"payload\":\""+LampProtocolTest.hex(state)+"\"").getBytes(StandardCharsets.US_ASCII);
    byte[] wrapped=new byte[8+json.length];System.arraycopy(json,0,wrapped,8,json.length);
    check(LampSegments.ledCount(wrapped)==200);
    state[23]=2;check(LampSegments.ledCount(state)==0);
    state[23]=1;state[4]=120;check(LampSegments.ledCount(state)==0);
    LampSegments.Reply fragments=new LampSegments.Reply();
    byte[] first=decode("44f80000004d360a7b22636f6465223a302c227061796c6f6164223a224541383130343030373730393233323536453436463042343634363430303030");
    byte[] last=decode("44f880011830313030354130303030303038303031303030303031227d");
    check(fragments.accept(last)==null);
    check(fragments.accept(first)==null);
    check(LampSegments.supportsSpatial(64,fragments.accept(last)));
    check(!LampSegments.supportsSpatial(64,null));
    state[4]=119;state[18]=90;
    check(LampSegments.supportsSpatial(64,state));
    check(!LampSegments.supportsSpatial(53,state));
    check(!LampSegments.supportsSpatial(64,Arrays.copyOf(state,19)));
    state[18]=89;check(!LampSegments.supportsSpatial(64,state));
    state[18]=90;state[4]=120;check(!LampSegments.supportsSpatial(64,state));
    state[4]=119;state[23]=2;check(!LampSegments.supportsSpatial(64,state));
    byte[][] bar=LampSegments.bar(254,90,65);
    check(bar.length==4&&(bar[0][17]&255)==0);
    int[] coverage=new int[90];
    for(int k=0;k<bar.length;k++){
      check((bar[k][1]&255)==((254+k)&255));
      for(int led=0;led<90;led++)if((bar[k][19+led/8]&(128>>(led&7)))!=0){
        check(coverage[led]==0);coverage[led]=k+1;
      }
    }
    check(coverage[0]==2&&coverage[29]==2&&coverage[30]==3&&coverage[59]==3);
    check(coverage[60]==4&&coverage[64]==4&&coverage[65]==1&&coverage[89]==1);
    check(LampSegments.bar(0,90,0).length==1);
    check(LampSegments.height(.003)==0&&LampSegments.height(.07)<LampSegments.height(.3)&&LampSegments.height(.9)==90);
    byte[] scene=LampSegments.testRainbow(9,65), slow=LampSegments.testRainbow(9,20);
    check(scene.length==51 && scene[1]==9 && scene[5]==43 && scene[6]==44 && scene[7]==11);
    check((scene[8]&255)==225 && scene[9]==1 && scene[11]==20 && scene[22]==7);
    check(scene[16]==65 && slow[16]==20);
    for(int i=0;i<scene.length;i++)if(i!=16)check(scene[i]==slow[i]);
    byte[] green=LampSegments.diagnosticScene(9,65,1), ice=LampSegments.diagnosticScene(9,65,2);
    check(green.length==31 && green[12]==9 && green[22]==2);
    check(ice.length==31 && ice[12]==6 && ice[22]==2);
    System.out.println("LampSegmentsTest OK");
  }
  private static byte[] decode(String hex){
    byte[] bytes=new byte[hex.length()/2];
    for(int i=0;i<bytes.length;i++)bytes[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
    return bytes;
  }
}

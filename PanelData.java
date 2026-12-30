package local.music.irtest;
final class PanelData {
 final String title,by,count,source;
 final boolean playing;
 static int theme(String s){return "deck".equals(s)?1:0;}
 static int sleeveDp(boolean wide,int width,int height){
  int column=wide?width/2:width;
  int cap=wide?Math.min(104,column-214):Math.min(152,column-192);
  return Math.max(wide?70:84,Math.min(cap,height-(wide?216:578)));
 }
 static String creditLines(String credit){
  int separator=credit.indexOf(" · ");
  return separator<0?credit:credit.substring(0,separator)+"\n"+credit.substring(separator+3);
 }
 PanelData(String msg){
  String[] lines=msg.split("\n",-1);String sep=" · Очередь: ";int cut=lines[0].lastIndexOf(sep);
  int i=cut>=0&&lines.length>2?1:0;
  count=i==1?lines[0].substring(cut+sep.length()):"";
  playing=lines[i].endsWith(" · играет");
  title=lines.length>i+1?lines[i+1]:msg;
  by=lines.length>i+2?lines[i+2]:"";
  source=i==1?"AIMP   /   "+lines[0].substring(0,cut).replace(" · Normal"," · По порядку"):lines.length>1?lines[0]:"";
 }
}

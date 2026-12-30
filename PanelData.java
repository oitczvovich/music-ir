package local.music.irtest;
final class PanelData {
 final String title,by,count,source;
 final boolean playing;
 static int theme(String s){return "deck".equals(s)?1:0;}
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

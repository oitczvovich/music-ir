package local.music.irtest;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class QuickKeysTest {
 public static void main(String[] args)throws Exception{
  assert QuickKeys.command("prev")==1&&QuickKeys.command("next")==3;
  assert QuickKeys.shouldRefresh(true,true,false);
  assert !QuickKeys.shouldRefresh(false,true,false) && !QuickKeys.shouldRefresh(true,false,false) && !QuickKeys.shouldRefresh(true,true,true);
  assert QuickKeys.refreshDelay(true)==4000 && QuickKeys.refreshDelay(false)==12000;
  assert QuickKeys.command("toggle")==2;
  assert QuickKeys.command("favorite")==7;
  assert QuickKeys.sameFavorite("key","peer",1,"key","peer",1);
  assert !QuickKeys.sameFavorite("old","peer",1,"key","peer",1);
  assert !QuickKeys.sameFavorite("key","other",1,"key","peer",1);
  assert !QuickKeys.sameFavorite("key","peer",2,"key","peer",1);
  assert !QuickKeys.sameFavorite("","peer",1,"","peer",1);
  assert QuickKeys.panelFavorite("key","peer",1,"","peer",1)==QuickKeys.FavoriteRoute.WAIT;
  assert QuickKeys.panelFavorite("key","peer",1,"key","peer",1)==QuickKeys.FavoriteRoute.SEND;
  assert QuickKeys.panelFavorite("key","peer",1,"other","peer",1)==QuickKeys.FavoriteRoute.DROP;
  assert QuickKeys.panelFavorite("key","peer",1,"","changed",1)==QuickKeys.FavoriteRoute.DROP;
  assert QuickKeys.panelFavorite("key","peer",1,"","peer",2)==QuickKeys.FavoriteRoute.DROP;
  assert QuickKeys.resolveFavorite("key","peer",1,"","peer",1,false)==QuickKeys.FavoriteRoute.DROP;
  assert QuickKeys.resolveFavorite("key","peer",1,"key","peer",1,false)==QuickKeys.FavoriteRoute.DROP;
  assert QuickKeys.resolveFavorite("key","peer",1,"key","peer",1,true)==QuickKeys.FavoriteRoute.SEND;
  int[] routed={0,0,0};
  boolean[] panel={false};
  java.util.function.BooleanSupplier panelRoute=()->{if(!panel[0])return false;routed[0]++;return true;};
  Runnable deferred=()->QuickKeys.afterPoll(true,panelRoute,()->routed[1]++,()->routed[2]++);
  panel[0]=true;deferred.run(); // Panel resumed after the tap, before the reply.
  assert Arrays.equals(routed,new int[]{1,0,0});
  panel[0]=false;deferred.run();
  assert Arrays.equals(routed,new int[]{1,1,0});
  QuickKeys.afterPoll(false,panelRoute,()->routed[1]++,()->routed[2]++);
  assert Arrays.equals(routed,new int[]{1,1,1});
  assert QuickKeys.favorite("S\t0\t1\t1\t1\t1:2:Song\nArtist\nAlbum\t_")==1;
  assert QuickKeys.favorite("S\t0\t1\t1\t2\t1:2:Song\nArtist\nAlbum\t_")==2;
  assert QuickKeys.favorite("S\t0\t1\t1\t1\t\t_")==0;
  ByteArrayOutputStream favorite=new ByteArrayOutputStream();
  QuickKeys.sendFavorite(new DataOutputStream(favorite),1,"1:2:Song\nArtist\nAlbum");
  DataInputStream fav=new DataInputStream(new ByteArrayInputStream(favorite.toByteArray()));
  assert fav.readInt()==RemotePolicy.ART_MAGIC&&fav.readUnsignedByte()==1&&fav.readUnsignedByte()==7&&fav.readUTF().equals("1:2:Song\nArtist\nAlbum")&&fav.available()==0;
  assert QuickKeys.command("down")==-1&&QuickKeys.command("up")==-2;
  assert QuickKeys.command("fiio_down")==5&&QuickKeys.command("fiio_up")==6;
  assert QuickKeys.command("mute")==-3;
  assert Arrays.equals(QuickKeys.ir(new ByteArrayInputStream("down:1 2\nmute:5 6\nup:3 4\n".getBytes()),-3),new int[]{5,6});
  for(String key:new String[]{null,"","power","stop","play","cdnext","NEXT"})assert QuickKeys.command(key)==0;
  for(int mode=0;mode<=2;mode++)for(int cmd:new int[]{1,2,3,5,6}){
   ByteArrayOutputStream data=new ByteArrayOutputStream();
   QuickKeys.send(new DataOutputStream(data),mode,cmd);
   DataInputStream in=new DataInputStream(new ByteArrayInputStream(data.toByteArray()));
   assert in.readInt()==RemotePolicy.ART_MAGIC&&in.readUnsignedByte()==mode&&in.readUnsignedByte()==cmd&&in.available()==0;
  }
  for(int cmd:new int[]{-2,-1,0,4,7,10})try{QuickKeys.send(new DataOutputStream(new ByteArrayOutputStream()),0,cmd);throw new AssertionError();}catch(IllegalArgumentException ok){}
  assert QuickKeys.title("S\t0\t1\t1\t0\t1:2:Song\nArtist\nAlbum\tQueue\nAIMP · играет\nSong").equals("Song");
  assert QuickKeys.title("S\t0\t1\t1\t0\t2:1:X\n\n\tFiiO Music · играет\nX").equals("X");
  assert QuickKeys.artist("S\t0\t1\t1\t0\t1:2:Song\nArtist\nAlbum\tQueue\nAIMP · играет\nSong").equals("Artist");
  assert QuickKeys.artist("S\t0\t1\t1\t0\t2:1:X\n\nAlbum\t_").isEmpty() && QuickKeys.artist("Нет сеанса").isEmpty();
  assert QuickKeys.playing("S\t0\t1\t1.0\t0\t\t_");
  assert !QuickKeys.playing("S\t0\t1\t0\t0\t\t_") && !QuickKeys.playing("S\t0\t1\tNaN\t0\t\t_") && !QuickKeys.playing("Нет сеанса");
  assert Arrays.equals(QuickKeys.ir(new ByteArrayInputStream("down:1 2\nup:3 4\n".getBytes()),-2),new int[]{3,4});
  try(InputStream stream=Files.newInputStream(Paths.get("assets/signals"))){
   int[] down=QuickKeys.down(stream);assert down.length==100;
   String expected=Files.readAllLines(Paths.get("assets/signals")).stream().filter(x->x.startsWith("down:")).findFirst().get();
   assert Arrays.equals(down,Arrays.stream(expected.substring(5).split(" ")).mapToInt(Integer::parseInt).toArray());
  }
  try{QuickKeys.down(new ByteArrayInputStream("up:1 2".getBytes()));throw new AssertionError();}catch(IOException ok){}
  System.out.println("Lock controls: transport, separate volume and track title OK");
 }
}

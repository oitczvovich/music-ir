package local.music.irtest;
import android.app.Activity;
import android.content.res.Configuration;
import android.os.Build;
import android.view.*;
import android.widget.*;

// Reserve the cutout and navigation bar on whichever side the display uses.
final class RemoteLayout {
 final boolean wide;
 final LinearLayout left,right;
 final float density;
 int dp(int n){return Math.round(n*density);}
 RemoteLayout(Activity a,boolean split,int side,int top,int bottom){
  Configuration cfg=a.getResources().getConfiguration();
  density=a.getResources().getDisplayMetrics().density;
  wide=split&&cfg.orientation==Configuration.ORIENTATION_LANDSCAPE&&cfg.screenWidthDp>=540;
  LinearLayout root=new LinearLayout(a);root.setBackgroundColor(((PlayerPanel)a).deck?0xff121314:0xff10151b);
  left=pane(a,root);right=wide?pane(a,root):left;
  root.setOnApplyWindowInsetsListener((v,i)->{
   int l=i.getSystemWindowInsetLeft(),r=i.getSystemWindowInsetRight();
   int t=i.getSystemWindowInsetTop(),b=i.getSystemWindowInsetBottom();
   if(Build.VERSION.SDK_INT>=28&&i.getDisplayCutout()!=null){
    DisplayCutout c=i.getDisplayCutout();l=Math.max(l,c.getSafeInsetLeft());r=Math.max(r,c.getSafeInsetRight());
    t=Math.max(t,c.getSafeInsetTop());b=Math.max(b,c.getSafeInsetBottom());
   }
   v.setPadding(l+dp(wide?6:side),t+dp(wide?4:top),r+dp(wide?6:side),b+dp(wide?4:bottom));return i;
  });
  a.setContentView(root);
 }
 LinearLayout pane(Activity a,LinearLayout root){
  ScrollView sc=new ScrollView(a);LinearLayout col=new LinearLayout(a);col.setOrientation(LinearLayout.VERTICAL);
  if(wide)col.setPadding(dp(6),0,dp(6),0);
  sc.addView(col);root.addView(sc,new LinearLayout.LayoutParams(0,-1,1));return col;
 }
}

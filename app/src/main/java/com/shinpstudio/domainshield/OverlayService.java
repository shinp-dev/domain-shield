package com.shinpstudio.domainshield;
import android.app.*;import android.content.*;import android.graphics.Color;import android.graphics.PixelFormat;import android.graphics.drawable.GradientDrawable;import android.net.VpnService;import android.os.*;import android.provider.Settings;import android.view.*;import android.widget.*;
public final class OverlayService extends Service {
 static volatile boolean visible=false;
 private WindowManager wm;private TextView chip;private final Handler handler=new Handler(Looper.getMainLooper());private long lastTap;private Boolean paintedOn;private FloatingBrowser browser;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private final Runnable refresh=new Runnable(){public void run(){if(chip==null)return;if(!Settings.canDrawOverlays(OverlayService.this)){stopSelf();return;}paint();handler.postDelayed(this,350);}};
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
 if(i!=null&&"hide".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
 if(chip!=null)return START_NOT_STICKY;
 if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY;}
 NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("overlay","フローティング操作",NotificationManager.IMPORTANCE_LOW));
 PendingIntent hide=PendingIntent.getService(this,2,new Intent(this,OverlayService.class).setAction("hide"),PendingIntent.FLAG_IMMUTABLE);
 PendingIntent open=PendingIntent.getActivity(this,3,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
 startForeground(2,new Notification.Builder(this,"overlay").setSmallIcon(R.drawable.shield).setContentTitle("Domain Shield 操作ボタン").setContentText("タップで設定を開く").setContentIntent(open).addAction(new Notification.Action.Builder(null,"ボタンを隠す",hide).build()).setOngoing(true).build());
 wm=getSystemService(WindowManager.class);chip=new TextView(this);chip.setTextSize(9);chip.setIncludeFontPadding(false);chip.setPadding(0,0,0,0);chip.setGravity(Gravity.CENTER);chip.setTextColor(Color.WHITE);chip.setOnClickListener(v->toggle());chip.setOnLongClickListener(v->{openBrowser();return true;});
 WindowManager.LayoutParams lp=new WindowManager.LayoutParams(dp(28),dp(18),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
 lp.gravity=Gravity.TOP|Gravity.LEFT;lp.x=0;lp.y=dp(1);
 try{wm.addView(chip,lp);visible=true;paint();handler.post(refresh);}catch(Exception e){chip=null;stopSelf();}return START_NOT_STICKY;}
 private void openBrowser(){if(browser!=null)return;FloatingBrowser candidate=new FloatingBrowser(this,wm,()->browser=null);browser=candidate;try{candidate.show();}catch(RuntimeException e){candidate.close();Toast.makeText(this,"ブラウザを表示できませんでした",Toast.LENGTH_SHORT).show();}}
 private void paint(){boolean on=ShieldVpn.running;if(paintedOn!=null&&paintedOn==on)return;paintedOn=on;chip.setText(on?"ON":"OFF");chip.setContentDescription((on?"通信チェックを停止":"通信チェックを開始")+"。長押しでブラウザ");GradientDrawable bg=new GradientDrawable();bg.setColor(on?0xE6C65A00:0xB0555555);bg.setCornerRadius(dp(4));chip.setBackground(bg);}
 private void toggle(){long now=SystemClock.elapsedRealtime();if(now-lastTap<250)return;lastTap=now;
 if(ShieldVpn.running){ShieldVpn.requestStop(this);return;}
 try{if(VpnService.prepare(this)!=null){startActivity(new Intent(this,MainActivity.class).setAction("prepare_vpn").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));}else startForegroundService(new Intent(this,ShieldVpn.class));}catch(Exception e){Toast.makeText(this,"アプリから通信チェックを開始してください",Toast.LENGTH_SHORT).show();}}
 @Override public void onDestroy(){handler.removeCallbacks(refresh);if(browser!=null)browser.close();if(chip!=null){try{wm.removeView(chip);}catch(Exception ignored){}chip=null;}visible=false;stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
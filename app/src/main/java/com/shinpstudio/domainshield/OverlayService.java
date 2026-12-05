package com.shinpstudio.domainshield;
import android.app.*;import android.content.*;import android.graphics.Color;import android.graphics.PixelFormat;import android.graphics.drawable.GradientDrawable;import android.net.VpnService;import android.os.*;import android.provider.Settings;import android.view.*;import android.widget.*;
public final class OverlayService extends Service {
 static volatile boolean visible=false;
 private WindowManager wm;private TextView chip;private final Handler handler=new Handler(Looper.getMainLooper());private long lastTap;private Boolean paintedOn;private FloatingBrowser browser;private WindowManager.LayoutParams chipLayout;private boolean destroying;private SharedPreferences positionPrefs;private ChipTouch chipTouch;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private final Runnable refresh=new Runnable(){public void run(){if(chip==null)return;if(!Settings.canDrawOverlays(OverlayService.this)){stopSelf();return;}paint();handler.postDelayed(this,350);}};
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
 if(i!=null&&"hide".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
 if(i!=null&&"close_browser".equals(i.getAction())){if(browser!=null)browser.close();if(chip==null)stopSelf();return START_NOT_STICKY;}
 if(chip!=null)return START_NOT_STICKY;
 if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY;}
 NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("overlay","フローティング操作",NotificationManager.IMPORTANCE_LOW));
 PendingIntent hide=PendingIntent.getService(this,2,new Intent(this,OverlayService.class).setAction("hide"),PendingIntent.FLAG_IMMUTABLE);
 PendingIntent open=PendingIntent.getActivity(this,3,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
 PendingIntent closeBrowser=PendingIntent.getService(this,4,new Intent(this,OverlayService.class).setAction("close_browser"),PendingIntent.FLAG_IMMUTABLE);
 startForeground(2,new Notification.Builder(this,"overlay").setSmallIcon(R.drawable.shield).setContentTitle("Domain Shield 操作ボタン").setContentText("短押しでON/OFF・長押しでブラウザ・ドラッグで移動").setContentIntent(open).addAction(new Notification.Action.Builder(null,"ボタンを隠す",hide).build()).addAction(new Notification.Action.Builder(null,"ブラウザを閉じる",closeBrowser).build()).setOngoing(true).build());
 wm=getSystemService(WindowManager.class);positionPrefs=getSharedPreferences("overlay_position",MODE_PRIVATE);chip=new TextView(this);chip.setTextSize(10);chip.setSingleLine(true);chip.setIncludeFontPadding(false);chip.setPadding(0,0,0,0);chip.setGravity(Gravity.CENTER);chip.setTextColor(Color.WHITE);chip.setOnClickListener(v->toggle());chip.setOnLongClickListener(v->{if(browser!=null)browser.close();else openBrowser();return true;});chipTouch=new ChipTouch();chip.setOnTouchListener(chipTouch);
 chipLayout=new WindowManager.LayoutParams(dp(36),dp(24),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
 chipLayout.gravity=Gravity.TOP|Gravity.LEFT;restorePosition();
 try{wm.addView(chip,chipLayout);visible=true;paint();handler.post(refresh);}catch(Exception e){chip=null;stopSelf();}return START_NOT_STICKY;}
 private void openBrowser(){if(browser!=null)return;FloatingBrowser candidate=new FloatingBrowser(this,wm,this::onBrowserClosed);browser=candidate;try{candidate.show();placeChip(true);}catch(RuntimeException e){candidate.close();Toast.makeText(this,"ブラウザを表示できませんでした",Toast.LENGTH_SHORT).show();}}
 private void onBrowserClosed(){browser=null;if(!destroying&&chip!=null){try{placeChip(false);}catch(RuntimeException e){stopSelf();}}}
 private void placeChip(boolean raise){
  if(chip==null)return;
  // Keep the chosen position when opening/closing the browser; only raise the window.
  clampPosition();
  if(raise&&chip.isAttachedToWindow())wm.removeViewImmediate(chip);
  if(chip.isAttachedToWindow())wm.updateViewLayout(chip,chipLayout);else wm.addView(chip,chipLayout);
  paintedOn=null;paint();
 }

 // Coordinates are relative to the available window area, excluding system bars and cutouts.
 private int[] limits(){
  WindowMetrics metrics=wm.getCurrentWindowMetrics();
  android.graphics.Rect bounds=metrics.getBounds();
  android.graphics.Insets in=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
  return new int[]{Math.max(0,bounds.width()-in.left-in.right-chipLayout.width),Math.max(0,bounds.height()-in.top-in.bottom-chipLayout.height)};
 }
 private void clampPosition(){int[] max=limits();chipLayout.x=Math.max(0,Math.min(max[0],chipLayout.x));chipLayout.y=Math.max(0,Math.min(max[1],chipLayout.y));}
 private void restorePosition(){int[] max=limits();chipLayout.x=Math.round(positionPrefs.getFloat("x",0f)*max[0]);chipLayout.y=positionPrefs.contains("y")?Math.round(positionPrefs.getFloat("y",0f)*max[1]):dp(1);clampPosition();}
 private void savePosition(){int[] max=limits();SharedPreferences.Editor e=positionPrefs.edit();if(max[0]>0)e.putFloat("x",(float)chipLayout.x/max[0]);if(max[1]>0)e.putFloat("y",(float)chipLayout.y/max[1]);e.apply();}
 @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);if(chipTouch!=null)chipTouch.cancel();handler.post(()->{if(chip!=null&&!destroying&&chip.isAttachedToWindow()){restorePosition();try{wm.updateViewLayout(chip,chipLayout);}catch(RuntimeException e){stopSelf();}}});}
 private final class ChipTouch implements View.OnTouchListener{
  private final int slop=ViewConfiguration.get(OverlayService.this).getScaledTouchSlop();
  private float x,y;private int startX,startY,pointer=-1;private boolean dragging,held;
  private final Runnable hold=()->{if(pointer!=-1&&!dragging&&chip!=null&&!destroying){held=true;chip.setPressed(false);chip.performLongClick();}};
  void cancel(){handler.removeCallbacks(hold);pointer=-1;if(chip!=null)chip.setPressed(false);dragging=false;held=false;}
  @Override public boolean onTouch(View v,MotionEvent e){
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     cancel();pointer=e.getPointerId(0);x=e.getRawX();y=e.getRawY();startX=chipLayout.x;startY=chipLayout.y;v.setPressed(true);handler.postDelayed(hold,ViewConfiguration.getLongPressTimeout());return true;
    case MotionEvent.ACTION_MOVE:
     if(pointer==-1||held)return true;
     float dx=e.getRawX()-x,dy=e.getRawY()-y;
     if(!dragging&&Math.hypot(dx,dy)>slop){dragging=true;handler.removeCallbacks(hold);v.setPressed(false);}
     if(dragging){chipLayout.x=startX+Math.round(dx);chipLayout.y=startY+Math.round(dy);clampPosition();try{wm.updateViewLayout(chip,chipLayout);}catch(RuntimeException ex){cancel();stopSelf();}}
     return true;
    case MotionEvent.ACTION_UP:
     boolean tap=pointer!=-1&&!dragging&&!held;if(dragging)savePosition();cancel();if(tap)v.performClick();return true;
    case MotionEvent.ACTION_POINTER_DOWN:
    case MotionEvent.ACTION_CANCEL:
     if(dragging)savePosition();cancel();return true;
    default:return true;
   }
  }
 }
 private void paint(){boolean on=ShieldVpn.running;if(paintedOn!=null&&paintedOn==on)return;paintedOn=on;chip.setText(on?"ON":"OFF");chip.setContentDescription((on?"通信チェックを停止":"通信チェックを開始")+(browser!=null?"。長押しでブラウザを閉じる":"。長押しでブラウザを開く")+"。ドラッグで移動");GradientDrawable bg=new GradientDrawable();bg.setColor(on?0xE6C65A00:0xB0555555);bg.setCornerRadius(dp(6));chip.setBackground(bg);}
 private void toggle(){long now=SystemClock.elapsedRealtime();if(now-lastTap<250)return;lastTap=now;
 if(ShieldVpn.running){ShieldVpn.requestStop(this);return;}
 try{if(VpnService.prepare(this)!=null){startActivity(new Intent(this,MainActivity.class).setAction("prepare_vpn").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));}else startForegroundService(new Intent(this,ShieldVpn.class));}catch(Exception e){Toast.makeText(this,"アプリから通信チェックを開始してください",Toast.LENGTH_SHORT).show();}}
 @Override public void onDestroy(){destroying=true;if(chipTouch!=null)chipTouch.cancel();handler.removeCallbacks(refresh);if(browser!=null)browser.close();if(chip!=null){try{wm.removeView(chip);}catch(Exception ignored){}chip=null;}visible=false;stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
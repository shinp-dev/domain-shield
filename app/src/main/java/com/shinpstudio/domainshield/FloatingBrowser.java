package com.shinpstudio.domainshield;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.Locale;

/** User-opened, independent WebView window; never changes the underlying app's activity. */
final class FloatingBrowser {
 private static final String HOME="https://www.google.com/";
 private static final int INK=0xff233139, BG=0xfff5f7f8, ACCENT=0xff126b63;
 private final Context context;
 private final WindowManager wm;
 private final Runnable onClosed;
 private final SharedPreferences prefs;
 private FrameLayout window;
 private WindowManager.LayoutParams layout;
 private LinearLayout pages;
 private EditText address;
 private ProgressBar progress;
 private Button back,forward;
 private WebView web;
 private boolean attached,closed;
 private final ArrayList<String> history=new ArrayList<>();
 FloatingBrowser(Context context,WindowManager wm,Runnable onClosed){
  this.context=context;this.wm=wm;this.onClosed=onClosed;this.prefs=context.getSharedPreferences("browser",Context.MODE_PRIVATE);
  try{JSONArray a=new JSONArray(prefs.getString("history","[]"));for(int i=0;i<a.length()&&i<40;i++)history.add(a.getString(i));}catch(Exception ignored){}
 }
 private int dp(int n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private Button button(String label,String desc,Runnable action){
  Button b=new Button(context);b.setText(label);b.setContentDescription(desc);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(INK);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(7),0,dp(7),0);b.setBackground(shape(0xffe4ebed,7));b.setOnClickListener(v->action.run());return b;
 }
 private void addButton(LinearLayout row,Button b,int width){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(width),dp(40));p.setMarginEnd(dp(4));row.addView(b,p);}
 void show(){
  if(closed)return;
  window=new FrameLayout(context){
   @Override public boolean dispatchKeyEvent(KeyEvent e){
    if(e.getKeyCode()==KeyEvent.KEYCODE_BACK&&e.getAction()==KeyEvent.ACTION_UP){if(address!=null&&address.hasFocus()){hideKeyboard();address.clearFocus();if(web!=null)web.requestFocus();}else if(web!=null&&web.canGoBack())web.goBack();else close();return true;}
    return super.dispatchKeyEvent(e);
   }
  };
  window.setBackgroundColor(Color.WHITE);
  pages=new LinearLayout(context);pages.setOrientation(LinearLayout.VERTICAL);pages.setBackgroundColor(BG);pages.setFocusableInTouchMode(true);window.addView(pages,new FrameLayout.LayoutParams(-1,-1));
  TextView handle=new TextView(context);handle.setText("━━  ドラッグで移動  ━━");handle.setGravity(Gravity.CENTER);handle.setTextSize(12);handle.setTextColor(Color.WHITE);handle.setBackgroundColor(ACCENT);handle.setContentDescription("ブラウザをドラッグして移動");
  handle.setOnTouchListener(new View.OnTouchListener(){
   private float startX,startY;private int windowX,windowY;
   @Override public boolean onTouch(View view,MotionEvent event){
    if(layout==null||!attached)return false;
    switch(event.getActionMasked()){
     case MotionEvent.ACTION_DOWN:startX=event.getRawX();startY=event.getRawY();windowX=layout.x;windowY=layout.y;return true;
     case MotionEvent.ACTION_MOVE:layout.x=windowX+Math.round(event.getRawX()-startX);layout.y=windowY+Math.round(event.getRawY()-startY);wm.updateViewLayout(window,layout);return true;
     case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:return true;
     default:return true;
    }
   }
  });
  pages.addView(handle,new LinearLayout.LayoutParams(-1,dp(40)));
  LinearLayout bar=new LinearLayout(context);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(6),dp(6),dp(6),dp(4));
  address=new EditText(context);address.setSingleLine(true);address.setTextSize(14);address.setTextColor(INK);address.setHint("検索またはURL");address.setSelectAllOnFocus(true);address.setPadding(dp(9),0,dp(9),0);address.setBackground(shape(Color.WHITE,8));address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);address.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
  bar.addView(address,new LinearLayout.LayoutParams(0,dp(42),1));
  addButton(bar,button("検索","検索または移動",this::submit),52);
  pages.addView(bar,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout controls=new LinearLayout(context);controls.setGravity(Gravity.CENTER_VERTICAL);controls.setPadding(dp(6),0,dp(2),dp(4));
  back=button("‹","戻る",()->{if(web!=null&&web.canGoBack())web.goBack();});forward=button("›","進む",()->{if(web!=null&&web.canGoForward())web.goForward();});
  addButton(controls,button("×","ブラウザを閉じる",this::close),44);addButton(controls,back,36);addButton(controls,forward,36);addButton(controls,button("更新","再読み込み",()->{if(web!=null)web.reload();}),46);addButton(controls,button("ホーム","Google検索",()->load(HOME)),54);addButton(controls,button("履歴","検索・閲覧履歴",this::showHistory),46);
  pages.addView(controls,new LinearLayout.LayoutParams(-1,-2));
  progress=new ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));pages.addView(progress,new LinearLayout.LayoutParams(-1,dp(2)));
  web=new WebView(context);web.setBackgroundColor(Color.WHITE);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);s.setMediaPlaybackRequiresUserGesture(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
  CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !isWeb(r.getUrl().toString());}
   @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap favicon){if(!closed){if(!address.hasFocus())address.setText(url);updateNavigation();}}
   @Override public void onPageFinished(WebView v,String url){if(!closed&&isWeb(url)){if(!address.hasFocus())address.setText(url);remember(url);updateNavigation();}}
  });
  web.setWebChromeClient(new WebChromeClient(){@Override public void onProgressChanged(WebView v,int value){if(!closed){progress.setProgress(value);progress.setVisibility(value>=100?View.INVISIBLE:View.VISIBLE);}}});
  web.setDownloadListener((url,agent,disposition,mime,length)->Toast.makeText(context,"ダウンロードは未対応です",Toast.LENGTH_SHORT).show());
  pages.addView(web,new LinearLayout.LayoutParams(-1,0,1));
  address.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_GO||action==EditorInfo.IME_ACTION_SEARCH||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_DOWN)){submit();return true;}return false;});
  // Fixed initial screen-sized dimensions: dragging changes only the window position.
  WindowMetrics metrics=wm.getCurrentWindowMetrics();
  android.graphics.Rect bounds=metrics.getBounds();
  android.graphics.Insets insets=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
  int width=Math.max(1,bounds.width()-insets.left-insets.right);
  int height=Math.max(1,bounds.height()-insets.top-insets.bottom);
  layout=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.OPAQUE);
  layout.gravity=Gravity.TOP|Gravity.LEFT;layout.x=0;layout.y=0;
  layout.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;layout.setTitle("Domain Shield Browser");
  wm.addView(window,layout);attached=true;pages.requestFocus();load(HOME);
 }
 private static boolean isWeb(String url){if(url==null)return false;Uri u=Uri.parse(url);String s=u.getScheme();return ("https".equalsIgnoreCase(s)||"http".equalsIgnoreCase(s))&&u.getHost()!=null;}
 private void submit(){if(address==null)return;String raw=address.getText().toString().trim();if(raw.isEmpty())return;
  String url;if(isWeb(raw))url=raw;else if(!raw.matches(".*\\s.*")&&!raw.contains("://")&&raw.matches("(?i)([a-z0-9-]+\\.)+[a-z0-9-]+(?::[0-9]+)?(?:[/?#].*)?"))url="https://"+raw;else url="https://www.google.com/search?q="+Uri.encode(raw);
  load(url);
 }
 private void load(String url){if(closed||web==null||!isWeb(url))return;hideKeyboard();address.clearFocus();address.setText(url);web.requestFocus();web.loadUrl(url);}
 private void hideKeyboard(){if(address!=null){InputMethodManager im=context.getSystemService(InputMethodManager.class);if(im!=null)im.hideSoftInputFromWindow(address.getWindowToken(),0);}}
 private void updateNavigation(){if(web!=null){back.setEnabled(web.canGoBack());forward.setEnabled(web.canGoForward());}}
 private void remember(String url){history.remove(url);history.add(0,url);while(history.size()>40)history.remove(history.size()-1);saveHistory();}
 private void saveHistory(){prefs.edit().putString("history",new JSONArray(history).toString()).apply();}
 private void showHistory(){
  if(closed||window==null)return;
  FrameLayout panel=new FrameLayout(context);panel.setBackgroundColor(0x66000000);window.addView(panel,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout content=new LinearLayout(context);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(12),dp(12),dp(12),dp(12));content.setBackground(shape(Color.WHITE,10));
  FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(-1,-1);pos.setMargins(dp(12),dp(52),dp(12),dp(20));panel.addView(content,pos);
  LinearLayout title=new LinearLayout(context);title.setGravity(Gravity.CENTER_VERTICAL);TextView t=new TextView(context);t.setText("閲覧履歴");t.setTextColor(INK);t.setTextSize(17);t.setTypeface(null,Typeface.BOLD);title.addView(t,new LinearLayout.LayoutParams(0,-2,1));addButton(title,button("消去","履歴を消去",()->{history.clear();saveHistory();if(web!=null)web.clearHistory();window.removeView(panel);}),50);addButton(title,button("×","履歴を閉じる",()->window.removeView(panel)),40);content.addView(title);
  ListView list=new ListView(context);ArrayList<String> snapshot=new ArrayList<>(history);list.setAdapter(new ArrayAdapter<>(context,android.R.layout.simple_list_item_1,snapshot));list.setOnItemClickListener((a,v,i,id)->{window.removeView(panel);load(snapshot.get(i));});content.addView(list,new LinearLayout.LayoutParams(-1,0,1));panel.setOnClickListener(v->window.removeView(panel));content.setClickable(true);
 }
 void close(){if(closed)return;closed=true;hideKeyboard();if(attached&&window!=null){try{wm.removeViewImmediate(window);}catch(RuntimeException ignored){}attached=false;}
  if(web!=null){web.stopLoading();web.onPause();if(web.getParent() instanceof android.view.ViewGroup parent)parent.removeView(web);web.destroy();web=null;CookieManager.getInstance().flush();}
  window=null;layout=null;onClosed.run();
 }
}
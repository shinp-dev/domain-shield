package com.shinpstudio.domainshield;
import android.content.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class Rules {
 static final Set<String> ORIGINAL=Set.of("doubleclick.net","googlesyndication.com","admob.com","googleadservices.com","applovin.com","applvn.com","unityads.unity3d.com","vungle.com","chartboost.com","adcolony.com","inmobi.com","ironsrc.com","supersonicads.com","adsrvr.org","adnxs.com","criteo.com","app-measurement.com","google-analytics.com","adjust.com","appsflyer.com","branch.io");
 static final Set<String> EXTRA=Set.of("ads.adfox.ru","an.yandex.ru","googletagmanager.com","static.hotjar.com","static.cloudflareinsights.com");
 static final Set<String> DEFAULT;
 static {HashSet<String> s=new HashSet<>(ORIGINAL);s.addAll(EXTRA);DEFAULT=Collections.unmodifiableSet(s);}
 private static volatile Set<String> publicRules;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("shield",Context.MODE_PRIVATE);}
 static synchronized void initialize(Context c){
  if(publicRules!=null)return;
  SharedPreferences p=prefs(c);
  if(!p.getBoolean("rules_v2",false)){
   SharedPreferences.Editor e=p.edit().putBoolean("rules_v2",true);
   if(p.contains("block")){Set<String> s=new HashSet<>(p.getStringSet("block",DEFAULT));s.addAll(EXTRA);e.putStringSet("block",s);}e.apply();
  }
  HashSet<String> s=new HashSet<>();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("adaway-hosts.txt"),StandardCharsets.UTF_8))){String l;while((l=r.readLine())!=null){int comment=l.indexOf('#');if(comment>=0)l=l.substring(0,comment);l=l.trim();if(l.isEmpty())continue;String[] a=l.split("\\s+");if(!a[0].equals("127.0.0.1")&&!a[0].equals("0.0.0.0"))continue;for(int i=1;i<a.length;i++){String d=Dns.normalize(a[i]);if(!d.isEmpty()&&!d.equals("127.0.0.1")&&!d.equals("0.0.0.0"))s.add(d);}}}catch(IOException e){android.util.Log.e("DomainShield","Bundled list unavailable",e);}
  publicRules=Collections.unmodifiableSet(s);
 }
 static Set<String> bundled(Context c){if(publicRules==null)initialize(c);return publicRules;}
 static boolean publicEnabled(Context c){return prefs(c).getBoolean("public_list",true);}
 static Set<String> raw(Context c,String k){if(publicRules==null)initialize(c);return prefs(c).getStringSet(k,k.equals("block")?DEFAULT:Collections.emptySet());}
 static Set<String> get(Context c,String k){return new HashSet<>(raw(c,k));}
 static void set(Context c,String k,Set<String> s){prefs(c).edit().putStringSet(k,new HashSet<>(s)).apply();}
 static void add(Context c,String k,String raw){String d=Dns.normalize(raw);if(d.isEmpty())return;Set<String>s=get(c,k);s.add(d);set(c,k,s);}
 static boolean blocked(Context c,String d){if(Dns.matches(d,raw(c,"allow")))return false;return Dns.matches(d,raw(c,"block"))||(publicEnabled(c)&&bundled(c).contains(d));}
}
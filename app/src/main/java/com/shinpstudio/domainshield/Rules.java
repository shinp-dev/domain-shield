package com.shinpstudio.domainshield;
import android.content.*;
import java.util.*;
final class Rules {
 static final Set<String> DEFAULT=Set.of("doubleclick.net","googlesyndication.com","admob.com","googleadservices.com","applovin.com","applvn.com","unityads.unity3d.com","vungle.com","chartboost.com","adcolony.com","inmobi.com","ironsrc.com","supersonicads.com","adsrvr.org","adnxs.com","criteo.com","app-measurement.com","google-analytics.com","adjust.com","appsflyer.com","branch.io");
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("shield",Context.MODE_PRIVATE);}
 static Set<String> get(Context c,String k){return new HashSet<>(prefs(c).getStringSet(k,k.equals("block")?DEFAULT:Collections.emptySet()));}
 static void set(Context c,String k,Set<String> s){prefs(c).edit().putStringSet(k,new HashSet<>(s)).apply();}
 static void add(Context c,String k,String raw){String d=Dns.normalize(raw);if(d.isEmpty())return;Set<String>s=get(c,k);s.add(d);set(c,k,s);}
 static boolean blocked(Context c,String d){return Dns.matches(d,get(c,"block"))&&!Dns.matches(d,get(c,"allow"));}
}
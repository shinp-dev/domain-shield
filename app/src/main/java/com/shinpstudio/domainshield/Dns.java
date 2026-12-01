package com.shinpstudio.domainshield;
import java.util.*;
import java.net.IDN;
final class Dns {
 record Question(String name,int end){}
 static int u16(byte[] b,int i){return ((b[i]&255)<<8)|(b[i+1]&255);}
 static void put(byte[] b,int i,int v){b[i]=(byte)(v>>>8);b[i+1]=(byte)v;}
 static Question question(byte[] b){
 if(b.length<17||u16(b,4)!=1||(b[2]&0xF8)!=0)return null;
 int p=12;StringBuilder s=new StringBuilder();
 while(p<b.length){int n=b[p++]&255;if(n==0)return p+4<=b.length&&s.length()>0?new Question(s.toString().toLowerCase(Locale.ROOT),p+4):null;
 if(n>63||p+n>b.length||s.length()+n>253)return null;if(s.length()>0)s.append('.');
 for(int i=0;i<n;i++){int c=b[p++]&255;if(c<33||c>126)return null;s.append((char)c);}}
 return null;}
 static byte[] error(byte[] req,Question q,int code){byte[] r=Arrays.copyOf(req,q.end());r[2]=(byte)(0x80|(req[2]&1));r[3]=(byte)(0x80|code);for(int i=6;i<12;i++)r[i]=0;return r;}
 static String normalize(String s){try{s=s.trim().toLowerCase(Locale.ROOT);while(s.endsWith("."))s=s.substring(0,s.length()-1);if(s.startsWith("*."))s=s.substring(2);s=IDN.toASCII(s,IDN.USE_STD3_ASCII_RULES);return s.contains(".")&&s.length()<=253?s:"";}catch(Exception e){return "";}}
 static boolean matches(String name,Set<String> rules){for(String d=name;!d.isEmpty();){if(rules.contains(d))return true;int p=d.indexOf('.');if(p<0)break;d=d.substring(p+1);}return false;}
 static int checksum(byte[] b,int off,int len){long sum=0;for(int i=0;i<len;i+=2)sum+=((b[off+i]&255)<<8)|(i+1<len?b[off+i+1]&255:0);while((sum>>>16)!=0)sum=(sum&65535)+(sum>>>16);return (int)(~sum)&65535;}
 static byte[] reply(byte[] req,int ihl,byte[] dns){byte[] out=new byte[28+dns.length];out[0]=0x45;put(out,2,out.length);out[8]=64;out[9]=17;System.arraycopy(req,16,out,12,4);System.arraycopy(req,12,out,16,4);put(out,10,checksum(out,0,20));put(out,20,u16(req,ihl+2));put(out,22,u16(req,ihl));put(out,24,8+dns.length);System.arraycopy(dns,0,out,28,dns.length);return out;}
}
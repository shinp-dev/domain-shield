package com.shinpstudio.domainshield;
import java.util.Set;
public class DnsTest {
 public static void main(String[] args){
 assert Dns.matches("ad.doubleclick.net",Set.of("doubleclick.net"));
 assert !Dns.matches("notdoubleclick.net",Set.of("doubleclick.net"));
 assert Dns.normalize(" *.Example.COM. ").equals("example.com");
 byte[] q={0,1,1,0,0,1,0,0,0,0,0,0,1,97,3,99,111,109,0,0,1,0,1};
 Dns.Question parsed=Dns.question(q);assert parsed!=null&&parsed.name().equals("a.com");
 byte[] response=Dns.error(q,parsed,3);assert (response[3]&15)==3;assert response[2]<0;
 assert Dns.question(new byte[4])==null;
 System.out.println("DNS tests passed");
 }
}
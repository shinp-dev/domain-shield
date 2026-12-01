package com.shinpstudio.domainshield;
import android.app.*;import android.content.*;import android.net.*;import android.os.*;import android.system.OsConstants;import android.system.Os;import android.system.StructPollfd;import android.system.ErrnoException;
import java.io.*;import java.net.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicLong;
public class ShieldVpn extends VpnService {
 record Event(long time,String name,String status){}
 static final ArrayDeque<Event> events=new ArrayDeque<>();
 static final AtomicLong blocked=new AtomicLong(),passed=new AtomicLong();
 static volatile boolean running=false;static volatile String state="停止中";
 private ParcelFileDescriptor tun;private Thread reader;private ExecutorService pool;private volatile int generation;private final Object writeLock=new Object();
 static synchronized void log(String d,String s){events.addFirst(new Event(System.currentTimeMillis(),d,s));while(events.size()>1000)events.removeLast();}
 static synchronized List<Event> history(){return new ArrayList<>(events);}
 @Override public int onStartCommand(Intent i,int f,int id){
 if(i!=null&&"stop".equals(i.getAction())){stopVpn();return START_NOT_STICKY;}if(running)return START_NOT_STICKY;
 try{NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("vpn","DNS保護",NotificationManager.IMPORTANCE_LOW));
 PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,ShieldVpn.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
 startForeground(1,new Notification.Builder(this,"vpn").setContentTitle("Domain Shield").setContentText("DNSフィルタリング中").setSmallIcon(R.drawable.shield).setContentIntent(pi).addAction(new Notification.Action.Builder(null,"停止",stop).build()).setOngoing(true).build());
 Builder b=new Builder().setSession("Domain Shield").setMtu(1500).addAddress("10.111.0.1",32).addDnsServer("10.111.0.2").addRoute("10.111.0.2",32).allowFamily(OsConstants.AF_INET6).setBlocking(false);
 b.addDisallowedApplication(getPackageName());tun=b.establish();if(tun==null)throw new IOException("VPN permission missing");
 int g=++generation;pool=new ThreadPoolExecutor(4,8,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(128),new ThreadPoolExecutor.AbortPolicy());running=true;state="稼働中";ParcelFileDescriptor sessionTun=tun;ExecutorService sessionPool=pool;reader=new Thread(()->loop(g,sessionTun,sessionPool),"shield-tun");reader.start();
 }catch(Exception e){state="起動失敗: "+e.getClass().getSimpleName();stopVpn();}return START_NOT_STICKY;}
 private void loop(int g,ParcelFileDescriptor sessionTun,ExecutorService sessionPool){try{FileDescriptor fd=sessionTun.getFileDescriptor();FileOutputStream out=new FileOutputStream(fd);StructPollfd poll=new StructPollfd();poll.fd=fd;poll.events=(short)OsConstants.POLLIN;StructPollfd[] polls={poll};byte[] buffer=new byte[65535];while(running&&g==generation){poll.revents=0;if(Os.poll(polls,250)==0)continue;if(!running||g!=generation)break;if((poll.revents&(OsConstants.POLLERR|OsConstants.POLLHUP|OsConstants.POLLNVAL))!=0)break;int n;try{n=Os.read(fd,buffer,0,buffer.length);}catch(ErrnoException e){if(e.errno==OsConstants.EAGAIN||e.errno==OsConstants.EINTR)continue;throw e;}if(n<=0)continue;if(n<28||(buffer[0]>>4&15)!=4||(buffer[9]&255)!=17)continue;int h=(buffer[0]&15)*4;if(h<20||n<h+8||Dns.u16(buffer,h+2)!=53||(Dns.u16(buffer,6)&0x3fff)!=0)continue;int len=Dns.u16(buffer,h+4);if(len<8||h+len>n)continue;
 byte[] req=Arrays.copyOf(buffer,h+len);byte[] dns=Arrays.copyOfRange(req,h+8,h+len);Dns.Question q=Dns.question(dns);if(q==null)continue;
 if(blockIfNeeded(g,out,req,h,dns,q))continue;
 try{sessionPool.execute(()->process(g,out,req,h,dns,q));}catch(RejectedExecutionException e){send(g,out,req,h,Dns.error(dns,q,2));}
 }}catch(Exception e){if(running&&g==generation)state="VPN通信エラー";}finally{new Handler(Looper.getMainLooper()).post(()->{if(g==generation&&running)stopVpn();});}}
 private boolean blockIfNeeded(int g,FileOutputStream out,byte[] req,int h,byte[] dns,Dns.Question q){if(!Rules.blocked(this,q.name())||Rules.prefs(this).getBoolean("monitor",false))return false;synchronized(writeLock){if(!running||g!=generation)return true;boolean drop="drop".equals(Rules.prefs(this).getString("block_response","nxdomain"));blocked.incrementAndGet();log(q.name(),drop?"遮断（破棄）":"遮断（NXDOMAIN）");if(!drop)send(g,out,req,h,Dns.error(dns,q,3));}return true;}
 private void process(int g,FileOutputStream out,byte[] req,int h,byte[] dns,Dns.Question q){if(!running||g!=generation)return;boolean match=Rules.blocked(this,q.name());byte[] response=resolve(dns);synchronized(writeLock){if(!running||g!=generation)return;if(response==null){log(q.name(),"DNS応答失敗");response=Dns.error(dns,q,2);}else{passed.incrementAndGet();log(q.name(),match?"遮断候補":"許可");}send(g,out,req,h,response);}}
 private byte[] resolve(byte[] dns){for(String ip:new String[]{"1.1.1.1","1.0.0.1"}){if(!running||Thread.currentThread().isInterrupted())return null;try(DatagramSocket s=new DatagramSocket()){if(!protect(s))continue;s.connect(InetAddress.getByName(ip),53);s.setSoTimeout(1800);s.send(new DatagramPacket(dns,dns.length));byte[] buf=new byte[4096];DatagramPacket p=new DatagramPacket(buf,buf.length);s.receive(p);byte[] r=Arrays.copyOf(buf,p.getLength());if(r.length<12||Dns.u16(r,0)!=Dns.u16(dns,0)||(r[2]&128)==0)continue;if((r[2]&2)!=0||r.length>1472)return null;return r;}catch(Exception ignored){}}return null;}
 private void send(int g,FileOutputStream out,byte[] req,int h,byte[] dns){synchronized(writeLock){if(!running||g!=generation)return;try{out.write(Dns.reply(req,h,dns));}catch(IOException ignored){}}}
 static void requestStop(Context c){c.startService(new Intent(c,ShieldVpn.class).setAction("stop"));}
 private void closeSession(){running=false;++generation;if(state.equals("稼働中"))state="停止中";ParcelFileDescriptor old=tun;tun=null;if(old!=null){try{old.close();}catch(IOException ignored){}}if(pool!=null){pool.shutdownNow();pool=null;}if(reader!=null){reader.interrupt();reader=null;}stopForeground(STOP_FOREGROUND_REMOVE);}
 private void stopVpn(){closeSession();stopSelf();}
 @Override public void onRevoke(){new Handler(Looper.getMainLooper()).post(this::stopVpn);}
 @Override public void onDestroy(){closeSession();super.onDestroy();}
}
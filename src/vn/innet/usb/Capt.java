// GPL-3.0. In Net controller adapted from alcovaibe/capt-usb-print.
package vn.innet.usb;
import java.io.*;
import java.util.*;
final class Capt {
 interface Port {void send(byte[] frame)throws IOException;int read(byte[] buffer)throws IOException;}
 interface Feedback {void report(String s);}
 final Port usb;final Feedback progress;
 int chunk,job,confirmed;boolean attempted;
 Capt(Port u,Feedback f){usb=u;progress=f;}
 static int word(byte[] a,int i){return (a[i]&255)|((a[i+1]&255)<<8);}
 static void put(byte[] a,int i,int v){a[i]=(byte)v;a[i+1]=(byte)(v>>>8);}
 static byte[] pair(int n){return new byte[]{(byte)n,(byte)(n>>8)};}
 static byte[] frame(int cmd,byte... data){
  if(data.length>65531)throw new IllegalArgumentException();
  byte[] a=new byte[4+data.length];put(a,0,cmd);put(a,2,a.length);
  System.arraycopy(data,0,a,4,data.length);return a;
 }
 Paper paper=Paper.a4();
 static byte[] descriptor(Paper p)throws IOException{
  byte[] a=new byte[40];a[2]=48;a[3]=42;a[4]=(byte)p.code;
  Arrays.fill(a,8,12,(byte)(31+4*Math.min(0,p.tone)));
  a[13]=17;a[14]=4;a[16]=a[17]=1;a[18]=2;
  put(a,26,p.w/8);put(a,28,p.h);put(a,30,p.w);put(a,32,p.h);a[36]=1;
  ByteArrayOutputStream d=new ByteArrayOutputStream();
  d.write(frame(0xd0a0,a));d.write(frame(0xd0a4,new byte[]{1,4,1,1,0,-7,0,0}));
  d.write(frame(0xd0a1));d.write(frame(0xd0a2));return frame(0xd0a9,d.toByteArray());
 }
 static void require(boolean ok,String error)throws IOException{if(!ok)throw new IOException(error);}
 byte[] query(int cmd,byte... data)throws IOException{
  String code=Integer.toHexString(cmd).toUpperCase(Locale.ROOT);usb.send(frame(cmd,data));
  byte[] buf=new byte[1024],pkt=new byte[1024];int size=0,need=4;
  for(int n=0;n<16 && size<need;n++){
   int got=usb.read(pkt);require(got>0 && got<=buf.length-size,"Mất phản hồi USB · "+code);
   System.arraycopy(pkt,0,buf,size,got);size+=got;
   if(size>=4){need=word(buf,2);require(word(buf,0)==cmd && need>=6 && need<=1024,"Sai phản hồi CAPT · "+code);}
  }
  require(size>=6 && size==need,"Thiếu dữ liệu CAPT · "+code);
  return Arrays.copyOfRange(buf,4,size);
 }
 byte[] ack(int cmd,byte... data)throws IOException{
  byte[] a=query(cmd,data);
  require(a[0]==0,String.format(Locale.ROOT,"Máy từ chối lệnh %04X · %02X. Kiểm tra máy có đang bận.",cmd,a[0]));
  return a;
 }
 void info()throws IOException{
  byte[] a=query(0xa1a1);
  require(a.length>=10 && word(a,8)>0 && word(a,6)>=64,"Thông tin bộ nhớ máy in không hợp lệ.");
  chunk=Math.min(0xff00,word(a,6));
 }
 static boolean done(byte[] s,int n){
  return (s[8]&4)==0 && word(s,14)==n && word(s,16)==n && word(s,18)==n && word(s,20)==n && word(s,34)==n;
 }
 byte[] checked()throws Exception{
  for(int k=0;;k++){
   byte[] s=query(0xa0a8);require(s.length>=36,"Thiếu bộ đếm trang.");
   if((s[1]&2)!=0){query(0xa0a1);s=query(0xa0a8);require(s.length>=36,"Thiếu trạng thái CAPT.");}
   if(word(s,12)==0 && s[9]==0 && (s[10]&255)==128 && (s[0]&128)==0)return s;
   if(k==0){Thread.sleep(200);continue;}
   if(s[10]==0 && (s[9]&64)!=0)throw new IOException("Máy báo hết giấy. Nạp giấy rồi kiểm tra tờ đã ra trước khi in lại.");
   throw new IOException(String.format(Locale.ROOT,"Kiểm tra nắp, giấy kẹt và đèn báo. CAPT %02X/%02X/%02X/%04X",s[0],s[9],s[10],word(s,12)));
  }
 }
 interface Condition{boolean ok(byte[] s);}
 byte[] waitFor(Condition condition,int seconds,String what)throws Exception{
  long start=System.nanoTime();
  do{byte[] s=checked();if(condition.ok(s))return s;Thread.sleep(140);}
  while(System.nanoTime()-start<seconds*1000000000L);
  throw new IOException("Quá thời gian chờ "+what+".");
 }
 void idle()throws Exception{waitFor(s->(s[1]&2)==0 && (s[0]&14)==0 && (s[8]&6)==0 && done(s,word(s,20)),12,"máy sẵn sàng");}
 void flag(int f)throws IOException{
  byte[] a=new byte[72];a[16]=(byte)f;a[17]=1;put(a,18,job);
  Calendar t=Calendar.getInstance();int z=-t.getTimeZone().getOffset(t.getTimeInMillis())/60000;
  put(a,20,z);put(a,22,z);put(a,24,t.get(Calendar.YEAR));a[26]=(byte)(1+t.get(Calendar.MONTH));
  a[27]=(byte)t.get(Calendar.DAY_OF_MONTH);a[28]=(byte)t.get(Calendar.HOUR_OF_DAY);
  a[29]=(byte)t.get(Calendar.MINUTE);a[30]=(byte)t.get(Calendar.SECOND);
  ack(0xe1a1,a);
 }
 void begin()throws Exception{
  info();idle();byte[] a=ack(0xa2a0,new byte[8]);require(a.length>=4 && word(a,2)!=0,"Máy chưa cấp mã lệnh in.");
  job=word(a,2);query(0xe0ba,pair(0));idle();flag(1);
  if((checked()[0]&16)==0){ack(0xe0a6,pair(0));waitFor(s->(s[0]&16)!=0,15,"khởi tạo");}
  ack(0xe0a4);ack(0xe0a3);ack(0xe0a2);ack(0xe0a5,new byte[]{-18,-37,-22,-83,0,0,0,0});
  byte[] s=waitFor(x->(x[0]&22)==0,15,"khởi động");require(done(s,0),"Bộ đếm chưa trở về 0. Kiểm tra lệnh in cũ.");
 }
 void start(int n)throws Exception{waitFor(s->word(s,14)==n,20,"máy giải mã trang");ack(0xe0a7,pair(n));}
 void sheet(List<byte[]> bands,int number,int total)throws Exception{
  require(bands.size()==paper.bands(),"Thiếu dữ liệu trang.");
  if(number==2)flag(2);
  attempted=true;usb.send(descriptor(paper));boolean started=false;int i=0;
  for(byte[] b:bands){
   require(b.length>0 && b.length<=80000,"Dải in không hợp lệ.");
   for(int off=0;off<b.length;off+=chunk){
    byte[] s=checked();require((s[0]&2)==0,"Máy chưa sẵn sàng nhận thêm dữ liệu.");
    if((s[4]&15)==0){
     if(!started){start(number);started=true;}
     waitFor(x->(x[4]&15)>0,20,"bộ nhớ máy in");
    }
    usb.send(frame(0xc0a0,Arrays.copyOfRange(b,off,Math.min(off+chunk,b.length))));
   }
   if(++i%11==0)progress.report("Gửi tờ "+number+"/"+total+"  ·  "+i*100/bands.size()+"%");
  }
  usb.send(frame(0xc0a4));if(!started)start(number);
  progress.report("Chờ máy nhả tờ "+number+"/"+total+"…");
  waitFor(s->done(s,number),90,"máy xác nhận tờ "+number);confirmed=number;
 }
 void end()throws IOException{flag(6);ack(0xe0a9,pair(job));job=0;}
}

package vn.innet.usb;
import java.io.*;
import java.util.*;
import static vn.innet.usb.Capt.*;
public class Sim implements Port {
 int cmd,reads,printed,sent,decode,starts,ends,flags,fail,job;
 byte[] reply;
 boolean offline=true;
 static void check(boolean b){if(!b)throw new AssertionError();}
 public void send(byte[] a)throws IOException{
  check(reply==null);cmd=word(a,0);check(word(a,2)==a.length);
  byte[] b=new byte[2];
  switch(cmd){
   case 0xa1a1:b=new byte[10];put(b,6,4096);put(b,8,4);break;
   case 0xa2a0:b=new byte[4];put(b,2,22);job++;if(fail==1)b[0]=(byte)140;break;
   case 0xa0a8:b=new byte[52];b[0]=(byte)(offline?16:0);b[4]=3;b[10]=(byte)128;
    for(int k:new int[]{14,16,18,20,34})put(b,k,printed);
    put(b,14,decode);
    if(fail==2){b[0]=18;b[10]=0;b[9]=64;}break;
   case 0xe0a5:offline=false;break;
   case 0xe1a1:check(word(a,22)==22);flags=10*flags+a[20];break;
   case 0xd0a9:check(a.length==68 && word(a,34)==620 && word(a,36)==7016);return;
   case 0xc0a0:check(a.length<=4100);sent++;if(fail==3)throw new IOException("Unplugged");return;
   case 0xc0a4:decode++;return;
   case 0xe0a7:starts++;check(word(a,4)==decode);printed=decode;break;
   case 0xe0a9:check(word(a,4)==22);ends++;break;
   case 0xe0ba:case 0xe0a4:case 0xe0a3:case 0xe0a2:break;
   default:throw new AssertionError(cmd);
  }
  reply=frame(cmd,b);if(fail==4)reply[0]=0;
 }
 public int read(byte[] b){int n=Math.min(12,reply.length);System.arraycopy(reply,0,b,0,n);reply=n==reply.length?null:Arrays.copyOfRange(reply,n,reply.length);reads++;return n;}
 public static void main(String[] x)throws Exception{
  for(int i=0;i<5;i++){
   Sim p=new Sim();p.fail=i;Capt a=new Capt(p,s->{});
   try{
    a.begin();for(int j=1;j<=2;j++)a.sheet(Collections.nCopies(110,new byte[5000]),j,2);a.end();
    check(i==0 && p.flags==126 && p.starts==2 && p.ends==1 && p.sent==440 && a.confirmed==2);
   }catch(IOException e){check(i>0 && p.starts==0 && p.sent<=1 && a.confirmed==0);System.out.println(e.getMessage());}
  }
  check(Plan.pages("1-3,5,3",7,1).equals(Arrays.asList(0,1,2,4)));
  for(String s:new String[]{"0","4-2","3,","9","500-9999"})try{Plan.pages(s,8,1);throw new AssertionError();}catch(IllegalArgumentException ok){}
  System.out.println("PASS · two sheets, split responses, device busy, no paper, unplug, malformed frame and page ranges");
 }
}

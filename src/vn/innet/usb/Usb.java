package vn.innet.usb;
import android.content.*;
import android.hardware.usb.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.*;

final class Usb implements Capt.Port,AutoCloseable {
 static final AtomicBoolean busy=new AtomicBoolean();
 static UsbManager manager(Context c){return (UsbManager)c.getSystemService(Context.USB_SERVICE);}
 static UsbDevice find(Context c){
  UsbDevice match=null;
  for(UsbDevice d:manager(c).getDeviceList().values())if(d.getVendorId()==0x04a9 && d.getProductId()==0x2676){
   if(match!=null)return null;match=d;
  }
  return match;
 }
 UsbDeviceConnection link;UsbInterface iface;UsbEndpoint in,out;
 Usb(Context c)throws IOException{
  if(!busy.compareAndSet(false,true))throw new IOException("Có lệnh in khác đang chạy.");
  try{
   UsbDevice d=find(c);UsbManager m=manager(c);
   Capt.require(d!=null,"Cắm một Canon LBP2900 qua cáp OTG.");
   Capt.require(m.hasPermission(d),"Mở In LBP2900 và cho phép truy cập USB.");
   for(int i=0;i<d.getInterfaceCount();i++){
    UsbInterface f=d.getInterface(i);
    if(f.getInterfaceClass()!=7 || f.getInterfaceSubclass()!=1 || f.getInterfaceProtocol()!=2)continue;
    in=out=null;
    for(int j=0;j<f.getEndpointCount();j++){
     UsbEndpoint e=f.getEndpoint(j);
     if(e.getType()==2){if(e.getDirection()==128)in=e;else out=e;}
    }
    if(in!=null && out!=null){iface=f;break;}
   }
   Capt.require(iface!=null,"Không thấy kênh USB hai chiều của LBP2900.");
   link=m.openDevice(d);Capt.require(link!=null && link.claimInterface(iface,true),"Cổng USB bận. Đóng ứng dụng in khác rồi cắm lại.");
  }catch(IOException|RuntimeException e){close();throw e;}
 }
 public void send(byte[] data)throws IOException{
  for(int offset=0;offset<data.length;){
   int n=link.bulkTransfer(out,data,offset,Math.min(16384,data.length-offset),5000);
   Capt.require(n>0,"Mất kết nối khi gửi USB.");offset+=n;
  }
 }
 public int read(byte[] b){return link.bulkTransfer(in,b,b.length,4000);}
 public void close(){
  try{if(link!=null){try{link.releaseInterface(iface);}finally{link.close();link=null;}}}
  finally{busy.set(false);}
 }
 static File copy(Context c,InputStream input)throws IOException{
  File f=File.createTempFile("net-",".job",c.getCacheDir());boolean success=false;
  try(InputStream in=input;FileOutputStream out=new FileOutputStream(f)){
   Capt.require(in!=null,"Không mở được tệp.");
   byte[] b=new byte[65536];int count=0,n;
   while((n=in.read(b))!=-1){count+=n;Capt.require(count<=134217728,"Tệp vượt quá 128 MB.");out.write(b,0,n);}
   Capt.require(count>0,"Không có dữ liệu.");success=true;return f;
  }finally{if(!success)f.delete();}
 }
 static class Run {
  volatile boolean stop; int confirmed;
  void print(Context c,File file,List<Integer> pages,int copies,Paper spec,Capt.Feedback f)throws Exception{
   try(Sheet doc=new Sheet(file);Usb port=new Usb(c)){
    Capt driver=new Capt(port,f);driver.paper=spec;
    if(pages==null){pages=new ArrayList<>();for(int i=0;i<doc.count;i++)pages.add(i);}
    int total=pages.size()*copies;Capt.require(copies>0 && copies<=99 && total>0 && total<=500,"Mỗi lần in tối đa 500 tờ.");
    try{
     outer:for(int j=0;j<copies;j++)for(int p:pages){
      if(stop)break outer;
      f.report("Chuẩn bị tờ "+(confirmed+1)+"/"+total+"  ·  600 dpi");
      List<byte[]> data=doc.prepare(p,spec);
      if(stop)break outer;
      if(confirmed==0)driver.begin();
      driver.sheet(data,confirmed+1,total);confirmed++;
     }
     if(driver.job!=0)driver.end();
    }catch(Exception e){
     throw new IOException(e.getMessage()+(driver.job!=0?"\nĐã xác nhận "+confirmed+" tờ. Kiểm tra khay trước khi in lại. Nếu máy bị treo, tắt rồi bật lại máy in.":""),e);
    }
   }
  }
 }
}

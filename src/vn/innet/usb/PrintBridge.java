package vn.innet.usb;
import android.print.*;
import android.printservice.*;
import android.printservice.PrintJob;
import android.os.*;
import android.hardware.usb.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;

public final class PrintBridge extends PrintService {
 static final PrintAttributes.MediaSize[] SIZES={PrintAttributes.MediaSize.ISO_A4,PrintAttributes.MediaSize.ISO_A5,PrintAttributes.MediaSize.JIS_B5,PrintAttributes.MediaSize.NA_LETTER,PrintAttributes.MediaSize.NA_LEGAL};
 void note(String message){getSharedPreferences("ink",0).edit().putString("last",android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis())+"  ·  "+message).apply();}
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 final Map<PrintJobId,Usb.Run> jobs=new HashMap<>();
 final Handler main=new Handler(Looper.getMainLooper());
 protected PrinterDiscoverySession onCreatePrinterDiscoverySession(){
  return new PrinterDiscoverySession(){
   boolean live;
   final Runnable refresh=new Runnable(){public void run(){
    if(!live)return;
    show();main.postDelayed(this,2000);
   }};
   void show(){
    PrinterId id=generatePrinterId("LBP2900");
    UsbDevice d=Usb.find(PrintBridge.this);
    boolean granted=d!=null && Usb.manager(PrintBridge.this).hasPermission(d);
    PrinterCapabilitiesInfo caps=new PrinterCapabilitiesInfo.Builder(id)
     .addMediaSize(SIZES[0],true).addMediaSize(SIZES[1],false).addMediaSize(SIZES[2],false)
     .addMediaSize(SIZES[3],false).addMediaSize(SIZES[4],false)
     .addResolution(new PrintAttributes.Resolution("600","600 dpi",600,600),true)
     .setColorModes(PrintAttributes.COLOR_MODE_MONOCHROME,PrintAttributes.COLOR_MODE_MONOCHROME)
     .setMinMargins(new PrintAttributes.Margins(237,237,237,237)).build();
    android.app.PendingIntent setup=android.app.PendingIntent.getActivity(PrintBridge.this,7,new android.content.Intent(PrintBridge.this,Home.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),android.app.PendingIntent.FLAG_IMMUTABLE);
    PrinterInfo p=new PrinterInfo.Builder(id,"Canon LBP2900 · In LBP2900",!granted?PrinterInfo.STATUS_UNAVAILABLE:
      Usb.busy.get()?PrinterInfo.STATUS_BUSY:PrinterInfo.STATUS_IDLE)
     .setDescription(granted?"USB  •  600 dpi  •  Vừa trang":"Mở In LBP2900 để kết nối USB").setInfoIntent(setup).setCapabilities(caps).build();
    addPrinters(Collections.singletonList(p));
   }
   public void onStartPrinterDiscovery(List<PrinterId> ids){if(!live){live=true;refresh.run();}}
   public void onStopPrinterDiscovery(){live=false;main.removeCallbacks(refresh);}
   public void onValidatePrinters(List<PrinterId> ids){show();}
   public void onStartPrinterStateTracking(PrinterId id){show();}
   public void onStopPrinterStateTracking(PrinterId id){}
   public void onDestroy(){onStopPrinterDiscovery();}
  };
 }
 protected void onPrintJobQueued(PrintJob job){
  if(!job.start())return;
  note("Đã nhận lệnh từ Android. Đang đọc PDF…");
  ParcelFileDescriptor data=job.getDocument().getData();
  if(data==null){note("Android không gửi dữ liệu PDF.");job.fail("Không nhận được PDF.");return;}
  Usb.Run run=new Usb.Run();jobs.put(job.getId(),run);
  int copies=job.getInfo().getCopies();
  PageRange[] ranges=job.getInfo().getPages();
  int declared=job.getDocument().getInfo()==null?-1:job.getDocument().getInfo().getPageCount();
  PrintAttributes attr=job.getInfo().getAttributes();
  int id=0;
  if(attr!=null && attr.getMediaSize()!=null){
   PrintAttributes.MediaSize m=attr.getMediaSize().asPortrait();
   for(int k=0;k<SIZES.length;k++)if(Math.abs(SIZES[k].getWidthMils()-m.getWidthMils())<20 && Math.abs(SIZES[k].getHeightMils()-m.getHeightMils())<20)id=k;
  }
  android.content.SharedPreferences prefs=getSharedPreferences("ink",0);
  int[] edges=Home.readEdges(prefs);
  Paper spec=new Paper(id,edges,0,prefs.getInt("zoom",100),false,prefs.getInt("mode",1),prefs.getInt("tone",0),false,prefs.getInt("anchor",4));
  worker.execute(()->{
   File file=null;PowerManager.WakeLock lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"InNet:Print");
   try{
    lock.acquire(1800000);file=Usb.copy(this,new ParcelFileDescriptor.AutoCloseInputStream(data));
    List<Integer> pages=null;
    try(Sheet s=new Sheet(file)){
     if(ranges!=null && ranges.length>0 && !PageRange.ALL_PAGES.equals(ranges[0])){
      long wanted=0;for(PageRange r:ranges)wanted+=(long)r.getEnd()-r.getStart()+1;
      if(s.count!=wanted){
       Capt.require((declared<=0||s.count==declared) && wanted<=500,"Chưa xác định được trang. Chọn PDF trong In LBP2900.");
       pages=new ArrayList<>();
       for(PageRange r:ranges){Capt.require(r.getEnd()<s.count,"Sai khoảng trang.");for(int i=r.getStart();i<=r.getEnd();i++)pages.add(i);}
      }
     }
    }
    note("Đã nhận PDF · "+spec.name());
    run.print(this,file,pages,copies,spec,s->main.post(()->{if(job.isStarted())job.setStatus(s);}));
    note((run.stop?"Đã dừng · ":"Hoàn tất · ")+run.confirmed+" tờ · "+Paper.names[spec.id]);
    main.post(()->{if(run.stop)job.cancel();else job.complete();});
   }catch(Exception|OutOfMemoryError e){note("Lỗi in · "+e.getMessage());main.post(()->job.fail("In LBP2900 · "+e.getMessage()));}
   finally{if(file!=null)file.delete();if(lock.isHeld())lock.release();main.post(()->jobs.remove(job.getId()));}
  });
 }
 protected void onRequestCancelPrintJob(PrintJob job){
  Usb.Run run=jobs.get(job.getId());if(run!=null)run.stop=true;else job.cancel();
 }
 public void onDestroy(){worker.shutdown();super.onDestroy();}
}

package vn.innet.usb;

import android.app.Service;
import android.os.*;
import android.content.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.libreoffice.kit.*;

public final class OfficeWorker extends Service {
 static final String FORMATS="doc docx ppt pptx pps ppsx xls xlsx odt odp ods rtf txt";
 static String extension(String name){
  String ext=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
  return Arrays.asList(FORMATS.split(" ")).contains(ext)?ext:"";
 }
 static String detect(File f,String title)throws IOException{
  String ext=extension(title);
  byte[] buf=new byte[1024];int n;
  try(InputStream in=new FileInputStream(f)){n=in.read(buf);}
  if(n>0 && new String(buf,0,n,"ISO-8859-1").contains("%PDF-"))return "";
  if(n>3 && buf[0]==80 && buf[1]==75){
   try(java.util.zip.ZipFile z=new java.util.zip.ZipFile(f)){
    if(z.getEntry("ppt/presentation.xml")!=null)return "pptx";
    if(z.getEntry("word/document.xml")!=null)return "docx";
    if(z.getEntry("xl/workbook.xml")!=null)return "xlsx";
   }
  }
  return ext;
 }
 static void clear(File root){
  File[] list=root.listFiles();if(list!=null)for(File f:list){if(f.isDirectory()&&!Files.isSymbolicLink(f.toPath()))clear(f);else f.delete();}
  root.delete();
 }
 static File convert(Context c,File src,String ext)throws Exception{
  if(ext.isEmpty())return src;
  File dir=Files.createTempDirectory(c.getCacheDir().toPath(),"convert-").toFile();
  CountDownLatch ready=new CountDownLatch(1);
  AtomicReference<String> result=new AtomicReference<>("Bộ chuyển đổi đã dừng. Hãy thử xuất PDF từ ứng dụng gốc.");
  Messenger callback=new Messenger(new Handler(Looper.getMainLooper(),m->{
   result.set(m.getData().getString("result","Không đọc được tệp."));ready.countDown();return true;
  }));
  ServiceConnection conn=new ServiceConnection(){
   public void onServiceConnected(ComponentName name,IBinder binder){
    Message m=Message.obtain();m.replyTo=callback;m.getData().putString("dir",dir.getName());m.getData().putString("ext",ext);
    try{new Messenger(binder).send(m);}catch(Exception e){ready.countDown();}
   }
   public void onServiceDisconnected(ComponentName n){ready.countDown();}
   public void onBindingDied(ComponentName n){ready.countDown();}
  };
  boolean bound=false;
  try{
   Capt.require(src.length()<=64L*1024*1024,"Tệp Office vượt 64 MB.");
   Files.move(src.toPath(),new File(dir,"input."+ext).toPath());
   bound=c.bindService(new Intent(c,OfficeWorker.class),conn,Context.BIND_AUTO_CREATE);
   Capt.require(bound&&ready.await(100,TimeUnit.SECONDS),"Quá thời gian chuyển đổi tài liệu.");
   Capt.require(result.get().isEmpty(),result.get());
   File out=new File(dir,"result.pdf");
   Capt.require(out.isFile() && out.length()>0 && out.length()<134217728L,"PDF sau chuyển đổi trống hoặc quá lớn.");
   Files.move(out.toPath(),src.toPath());return src;
  }finally{
   if(bound)c.unbindService(conn);
   clear(dir);
  }
 }
 final AtomicBoolean running=new AtomicBoolean();
 public IBinder onBind(Intent i){return new Messenger(new Handler(Looper.getMainLooper(),m->{
  if(!running.compareAndSet(false,true))return true;
  Messenger reply=m.replyTo;String sub=m.getData().getString("dir"),ext=m.getData().getString("ext");
  new Handler(Looper.getMainLooper()).postDelayed(()->android.os.Process.killProcess(android.os.Process.myPid()),98000);
  new Thread(()->{
   String error="";
   try{File dir=new File(getCacheDir(),sub);process(dir,ext);}
   catch(Throwable e){android.util.Log.e("InNetOffice","Conversion error",e);
    error="Không chuyển được tệp "+ext.toUpperCase(Locale.ROOT)+". Kiểm tra mật khẩu hoặc xuất PDF từ ứng dụng gốc.";}
   Message answer=Message.obtain();answer.getData().putString("result",error);
   try{reply.send(answer);}catch(Exception ignored){}
  },"InNetOffice").start();return true;
 })).getBinder();}
 public boolean onUnbind(Intent i){android.os.Process.killProcess(android.os.Process.myPid());return false;}
 void process(File dir,String ext)throws Exception{
  File engine=new File(dir,"engine");unpack("unpack",engine);
  File cfg=new File(engine,"etc/fonts/fonts.conf");
  String fontXml=new String(Files.readAllBytes(cfg.toPath()),"UTF-8").replace("/data/data/org.documentfoundation.libreoffice/fontconfig",new File(engine,"fontconfig").getPath());
  try(InputStream is=getAssets().open("office-font-aliases.xml"); ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
   pump(is,bytes);fontXml=fontXml.replace("</fontconfig>",bytes.toString("UTF-8")+"\n</fontconfig>");
  }
  Files.write(cfg.toPath(),fontXml.getBytes("UTF-8"));
  LibreOfficeKit.initializeLibrary();
  LibreOfficeKit.putenv("HOME="+engine.getPath());
  LibreOfficeKit.putenv("TMPDIR="+dir.getPath());
  LibreOfficeKit.init(this,engine,false);
  Office office=new Office(Objects.requireNonNull(LibreOfficeKit.getLibreOfficeKitHandle()));
  Document d=Objects.requireNonNull(office.documentLoad(new File(dir,"input."+ext).toURI().toASCIIString()));
  try{
   if(d.getDocumentType()==Document.DOCTYPE_SPREADSHEET)d.configureCalcFitWidth(new int[0]);
   Capt.require(d.saveAs(new File(dir,"result.pdf").toURI().toASCIIString(),"pdf","")!=0,"Office PDF");
  }finally{d.destroy();}
 }
 static void pump(InputStream in,OutputStream out)throws IOException{
  byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
 }
 void unpack(String path,File dest)throws IOException{
  dest.mkdirs();
  for(String part:getAssets().list(path)){
   File target=new File(dest,part);String item=path+"/"+part;
   if(getAssets().list(item).length>0)unpack(item,target);
   else try(InputStream in=getAssets().open(item);OutputStream out=new FileOutputStream(target)){pump(in,out);}
  }
 }
}

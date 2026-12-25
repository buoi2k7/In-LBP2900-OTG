package vn.innet.usb;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import java.util.*;
import java.io.*;

final class Sheet implements AutoCloseable {
 static { System.loadLibrary("ink"); }
 static native byte[] encode(Bitmap band,int rows,boolean last,int style,int tone,int[] errors);

 PdfRenderer pdf; Bitmap image;
 int count=1;
 Sheet(File file)throws IOException{
  if(file==null)return;
  boolean isPdf;
  try(FileInputStream in=new FileInputStream(file)){
   byte[] b=new byte[1024];int len=in.read(b);
   isPdf=len>0 && new String(b,0,len,"ISO-8859-1").contains("%PDF-");
  }
  if(isPdf){
   ParcelFileDescriptor p=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
   try{pdf=new PdfRenderer(p);}catch(Exception e){p.close();throw new IOException("Không đọc được PDF. Kiểm tra mật khẩu hoặc tệp bị lỗi.");}
   count=pdf.getPageCount();
   if(count<1){pdf.close();throw new IOException("PDF trống.");}
  }else{
   image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(d,i,s)->{
    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
    int w=i.getSize().getWidth(),h=i.getSize().getHeight();
    double scale=Math.min(1,Math.min(6800.0/Math.max(w,h),Math.sqrt(14000000.0/w/h)));
    d.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
   });
  }
 }
 public void close(){if(pdf!=null)pdf.close();if(image!=null)image.recycle();}
 static void sample(Canvas c,Paper spec){
  c.save();c.scale(Paper.MM,Paper.MM);c.translate(spec.inset(0)/Paper.MM,spec.inset(1)/Paper.MM);
  float w=spec.width()/Paper.MM,h=spec.height()/Paper.MM;
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.BLACK);
  float font=Math.min(1,w/105);
  p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(4*font);
  c.drawText("IN NÉT     /     CANON LBP2900",.5f,6,p);
  p.setTextSize(8*font);c.drawText("Trang in thử",.5f,21,p);
  p.setTypeface(Typeface.DEFAULT);p.setTextSize(4*font);
  c.drawText(spec.name()+"    •    600 dpi",.5f,31,p);
  p.setStrokeWidth(.3f);c.drawLine(.5f,36,w-.5f,36,p);
  c.drawText("Trái "+spec.edges[0]+"    Trên "+spec.edges[1]+"    Phải "+spec.edges[2]+"    Dưới "+spec.edges[3]+" mm",.5f,47,p);
  c.drawText("Tiếng Việt có dấu   •   Đường phố mùa thu",.5f,56,p);
  c.drawText("Độ đậm "+spec.tone+"   •   "+(spec.style==1?"Chữ và ảnh":"Chữ nét"),.5f,65,p);
  float bw=(w-1)/10;
  for(int i=0;i<10;i++){int g=Math.round(i*24f);p.setColor(Color.rgb(g,g,g));c.drawRect(.5f+i*bw,71,.5f+(i+1)*bw,80,p);}
  p.setColor(Color.BLACK);p.setTextSize(3.8f*font);
  int len=Math.min(100,10*(int)((w-2)/10));
  c.translate(.5f,h-18);c.drawLine(0,0,len,0,p);
  for(int i=0;i<=len;i+=10)c.drawLine(i,-3,i,3,p);
  c.drawText("Đo giữa hai vạch ngoài cùng  •  "+len+" mm",0,12,p);
  c.restore();
 }
 // Source coordinates are PDF points or original decoded image pixels.
 static final class Frame {
  final Bitmap bitmap;
  final int w,h;
  final boolean photo;
  final RectF ink;
  Frame(Bitmap b,int width,int height,boolean image,RectF bounds){
   bitmap=b;w=width;h=height;photo=image;ink=bounds;
  }
  Matrix layout(Paper spec){
   RectF box=spec.trim?ink:new RectF(0,0,w,h);
   int degrees=spec.angle(w,h);boolean sideways=Math.abs(degrees)==90;
   float s=spec.scale(box.width(),box.height(),degrees,photo);
   Matrix m=new Matrix();m.setTranslate(-box.centerX(),-box.centerY());m.postRotate(degrees);
   m.postScale(s,s);
   m.postTranslate(spec.centerX(s*(sideways?box.height():box.width())),spec.centerY(s*(sideways?box.width():box.height())));
   return m;
  }
 }
 Bitmap raster(PdfRenderer.Page page,int w,int h,int max){
  float f=(float)max/Math.max(w,h);if(page==null)f=Math.min(1,f);
  int x=Math.max(1,Math.round(f*w)),y=Math.max(1,Math.round(f*h));
  Bitmap b=Bitmap.createBitmap(x,y,Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);
  Matrix m=new Matrix();m.setScale(x/(float)w,y/(float)h);
  if(page!=null)page.render(b,null,m,PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
  else new Canvas(b).drawBitmap(image,m,new Paint(Paint.FILTER_BITMAP_FLAG));
  return b;
 }
 // Use exactly the same thumbnail for edge detection in the editor and in the 600 dpi path.
 RectF bounds(PdfRenderer.Page page,int w,int h){
  Bitmap b=raster(page,w,h,1400);
  int x=b.getWidth(),y=b.getHeight(),l=x,t=y,r=-1,d=-1;
  int[] row=new int[x];
  for(int j=0;j<y;j++){
   b.getPixels(row,0,x,0,j,x,1);
   for(int i=0;i<x;i++){
    int v=row[i];if(Color.red(v)>=248&&Color.green(v)>=248&&Color.blue(v)>=248)continue;
    l=Math.min(l,i);t=Math.min(t,j);r=Math.max(r,i);d=j;
   }
  }
  b.recycle();
  if(r<0 || r-l<x*.06f || d-t<y*.06f)return new RectF(0,0,w,h);
  return new RectF(Math.max(0,l-3)*(float)w/x,Math.max(0,t-3)*(float)h/y,Math.min(x,r+4)*(float)w/x,Math.min(y,d+4)*(float)h/y);
 }
 Frame frame(PdfRenderer.Page page,boolean preview,boolean trim){
  if(page==null&&image==null)return new Frame(null,0,0,false,null);
  int w=page==null?image.getWidth():page.getWidth(),h=page==null?image.getHeight():page.getHeight();
  RectF box=trim?bounds(page,w,h):new RectF(0,0,w,h);
  return new Frame(preview?raster(page,w,h,2500):null,w,h,image!=null,box);
 }
 Frame preview(int i){
  try(PdfRenderer.Page page=pdf!=null?pdf.openPage(i):null){return frame(page,true,true);}
 }
 void draw(Bitmap dst,PdfRenderer.Page page,int top,Paper spec,Matrix layout){
  dst.eraseColor(Color.WHITE);
  if(layout==null){Canvas c=new Canvas(dst);c.translate(0,-top);sample(c,spec);return;}
  Rect clip=new Rect(spec.inset(0),Math.max(0,spec.inset(1)-top),spec.w-spec.inset(2),Math.min(dst.getHeight(),spec.h-spec.inset(3)-top));
  if(clip.isEmpty())return;
  Matrix m=new Matrix(layout);m.postTranslate(0,-top);
  if(page!=null)page.render(dst,clip,m,PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
  else{Canvas c=new Canvas(dst);c.clipRect(clip);c.drawBitmap(image,m,new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG));}
 }
 List<byte[]> prepare(int index,Paper spec)throws Exception{
  ArrayList<byte[]> bands=new ArrayList<>(spec.bands());int[] carry=new int[spec.w+2];
  Bitmap b=Bitmap.createBitmap(spec.w,64,Bitmap.Config.ARGB_8888);
  try(PdfRenderer.Page page=pdf!=null?pdf.openPage(index):null){
   Matrix transform=page==null&&image==null?null:frame(page,false,spec.trim).layout(spec);
   for(int y=0;y<spec.h;y+=64){
    int lines=Math.min(spec.h-y,64);draw(b,page,y,spec,transform);
    byte[] data=encode(b,lines,y+lines==spec.h,spec.style,spec.tone,carry);
    Capt.require(data!=null && data.length>0,"Nén dải ảnh thất bại.");bands.add(data);
   }
  }finally{b.recycle();}
  return bands;
 }
}

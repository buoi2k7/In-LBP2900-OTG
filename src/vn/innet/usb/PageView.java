package vn.innet.usb;
import android.graphics.*;
import android.view.*;
import android.content.Context;

// Only this view draws the sheet outline and the editing guides.
final class PageView extends View {
 Sheet.Frame frame;
 Paper paper=Paper.a4();
 boolean guides;
 final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG),imagePaint=new Paint(Paint.FILTER_BITMAP_FLAG);
 final float dp;
 final RectF rect=new RectF();
 float zoom=1,dx,dy,base;
 int drag=-1;
 interface OnEdge {void set(int i,int value);}
 OnEdge edit;
 ScaleGestureDetector pinch;GestureDetector tap;
 PageView(Context ctx,boolean interactive){
  super(ctx);dp=getResources().getDisplayMetrics().density;
  if(!interactive)return;
  pinch=new ScaleGestureDetector(ctx,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   public boolean onScale(ScaleGestureDetector d){magnify(d.getScaleFactor(),d.getFocusX(),d.getFocusY());return true;}
  });
  pinch.setQuickScaleEnabled(false);
  tap=new GestureDetector(ctx,new GestureDetector.SimpleOnGestureListener(){
   public boolean onDown(MotionEvent e){return true;}
   public boolean onDoubleTap(MotionEvent e){if(zoom>1)reset();else magnify(2.6f,e.getX(),e.getY());return true;}
   public boolean onScroll(MotionEvent a,MotionEvent b,float x,float y){
    if(!pinch.isInProgress()&&zoom>1){dx-=x;dy-=y;invalidate();}return true;
   }
  });
 }
 void reset(){zoom=1;dx=dy=0;invalidate();}
 void magnify(float delta,float x,float y){
  float z=Math.max(1,Math.min(6,zoom*delta)),k=z/zoom;
  dx=dx*k+(x-getWidth()/2f)*(1-k);dy=dy*k+(y-getHeight()/2f)*(1-k);zoom=z;invalidate();
 }
 void show(Sheet.Frame src,Paper p,boolean dashed){
  if(p.id!=paper.id||src!=frame||guides!=dashed)reset();
  paper=p;frame=src;guides=dashed;
  float k=(float)Math.pow(1.17,p.tone),contrast=p.style==0?2.4f:1;
  float offset=(1-k)*255*contrast+(1-contrast)*159;
  if(p.tone<0)offset=Math.max(offset,-p.tone*16);
  float a=k*.2126f*contrast,b=k*.7152f*contrast,c=k*.0722f*contrast;
  imagePaint.setColorFilter(new ColorMatrixColorFilter(new float[]{a,b,c,0,offset,a,b,c,0,offset,a,b,c,0,offset,0,0,0,1,0}));
  invalidate();
 }
 float clamp(float v,float max){return Math.max(-max,Math.min(max,v));}
 protected void onDraw(Canvas c){
  Paper p=paper;
  float pad=dp*(guides?14:9);
  base=Math.min((getWidth()-2*pad)/p.w,(getHeight()-2*pad)/p.h)*zoom;
  if(base<=0)return;
  float w=base*p.w,h=base*p.h;
  dx=clamp(dx,Math.max(0,(w-getWidth())/2+pad));dy=clamp(dy,Math.max(0,(h-getHeight())/2+pad));
  float x=(getWidth()-w)/2+dx,y=(getHeight()-h)/2+dy;
  line.setStyle(Paint.Style.FILL);line.setColor(0x200f2326);c.drawRect(x+2*dp,y+3*dp,x+w+2*dp,y+h+3*dp,line);
  c.save();c.translate(x,y);c.scale(base,base);c.clipRect(0,0,p.w,p.h);c.drawColor(Color.WHITE);
  if(frame!=null){
   if(frame.bitmap==null)Sheet.sample(c,p);
   else{
    c.clipRect(p.inset(0),p.inset(1),p.w-p.inset(2),p.h-p.inset(3));
    c.concat(frame.layout(p));c.drawBitmap(frame.bitmap,null,new RectF(0,0,frame.w,frame.h),imagePaint);
   }
  }
  c.restore();
  line.setStyle(Paint.Style.STROKE);line.setColor(Color.BLACK);line.setStrokeWidth(dp*1.1f);c.drawRect(x,y,x+w,y+h,line);
  if(!guides)return;
  rect.set(x+p.inset(0)*base,y+p.inset(1)*base,x+w-p.inset(2)*base,y+h-p.inset(3)*base);
  line.setColor(Home.GREEN);line.setStrokeWidth(dp);line.setPathEffect(new DashPathEffect(new float[]{4*dp,3*dp},0));
  c.drawRect(rect,line);line.setPathEffect(null);
  for(int i=0;i<4;i++){
   float cx=i==0?rect.left:i==2?rect.right:rect.centerX(),cy=i==1?rect.top:i==3?rect.bottom:rect.centerY();
   line.setStyle(Paint.Style.FILL);line.setColor(Color.WHITE);c.drawCircle(cx,cy,6*dp,line);
   line.setColor(Home.GREEN);c.drawCircle(cx,cy,4.5f*dp,line);
  }
 }
 public boolean onTouchEvent(MotionEvent e){
  if(tap==null)return super.onTouchEvent(e);
  float x=e.getX(),y=e.getY();int action=e.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN&&guides&&edit!=null){
   for(int i=0;i<4;i++){
    float cx=i==0?rect.left:i==2?rect.right:rect.centerX(),cy=i==1?rect.top:i==3?rect.bottom:rect.centerY();
    if(Math.hypot(x-cx,y-cy)<18*dp){drag=i;break;}
   }
  }
  if(drag>=0){
   if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)drag=-1;
   else if(action==MotionEvent.ACTION_MOVE&&e.getPointerCount()==1&&base>0){
    float u=(x-getWidth()/2f-dx)/base+paper.w/2f,v=(y-getHeight()/2f-dy)/base+paper.h/2f;
    int value=Math.round((drag==0?u:drag==1?v:drag==2?paper.w-u:paper.h-v)/Paper.MM);
    edit.set(drag,Math.max(Paper.MIN,Math.min(Paper.MAX,value)));
   }
   return true;
  }
  pinch.onTouchEvent(e);tap.onTouchEvent(e);return true;
 }
}

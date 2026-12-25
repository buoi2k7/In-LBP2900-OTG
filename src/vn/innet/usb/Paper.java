package vn.innet.usb;

// Paper is fed short edge first. Dimensions in dots at 600 dpi, width byte-aligned.
final class Paper {
 static final String[] names={"A4","A5","B5 (JIS)","Letter","Legal"};
 static final String[] sizes={"210 × 297 mm","148 × 210 mm","182 × 257 mm","216 × 279 mm","216 × 356 mm"};
 static final int[][] media={{4960,7016,2},{3496,4960,3},{4296,6071,7},{5104,6600,13},{5104,8400,12}};
 static final String[] turns={"Tự xoay cho vừa","Giữ chiều gốc","Xoay phải 90°","Xoay trái 90°","Xoay 180°"};
 static final int MIN=6, MAX=50;
 static final float MM=600f/25.4f;
 final int id,w,h,code,rotation,percent,tone,style,anchor;
 final int[] edges;
 final boolean original,trim;
 Paper(int index,int edge,int turn,int scale,boolean actual,int mode,int density){
  this(index,new int[]{edge,edge,edge,edge},turn,scale,actual,mode,density,false,4);
 }
 Paper(int index,int[] values,int turn,int scale,boolean actual,int mode,int density,boolean crop,int align){
  id=index;w=media[index][0];h=media[index][1];code=media[index][2];
  edges=values.clone();
  for(int i=0;i<4;i++)edges[i]=Math.max(MIN,Math.min(MAX,edges[i]));
  rotation=turn;percent=Math.max(50,Math.min(100,scale));
  original=actual;style=mode;tone=Math.max(-4,Math.min(4,density));
  trim=crop;anchor=align;
 }
 static Paper a4(){return new Paper(0,7,0,100,false,1,0);}
 int bands(){return (h+63)/64;}
 int angle(int x,int y){return rotation==0?(x>y?90:0):new int[]{0,0,90,-90,180}[rotation];}
 int inset(int i){return (int)Math.ceil(edges[i]*600/25.4);}
 int width(){return w-inset(0)-inset(2);}
 int height(){return h-inset(1)-inset(3);}
 float centerX(float size){return inset(0)+size/2+(width()-size)*(anchor%3)*.5f;}
 float centerY(float size){return inset(1)+size/2+(height()-size)*(anchor/3)*.5f;}
 float factor(int x,int y,boolean photo){return scale(x,y,angle(x,y),photo);}
 float scale(float x,float y,int degrees,boolean photo){
  boolean rotate=Math.abs(degrees)==90;
  float fit=Math.min(width()/(rotate?y:x),height()/(rotate?x:y));
  return (original&&!photo?Math.min(fit,600f/72):fit)*percent/100;
 }
 String margins(){
  if(edges[0]==edges[1]&&edges[1]==edges[2]&&edges[2]==edges[3])return edges[0]+" mm";
  return edges[0]+" / "+edges[1]+" / "+edges[2]+" / "+edges[3]+" mm";
 }
 String name(){return names[id]+"  ·  "+sizes[id];}
 String scaleText(){return (original?"Tối đa cỡ gốc":"Vừa trang")+(percent==100?"":" × "+percent+"%");}
}

package vn.innet.usb;
public class Geometry{
 static void check(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  int cases=0;
  for(int k=0;k<5;k++)for(int turn=0;turn<5;turn++)for(int margin:new int[]{6,7,15,25})
  for(boolean original:new boolean[]{true,false})for(int zoom:new int[]{50,85,100})for(int ink:new int[]{-4,0,4}){
   Paper p=new Paper(k,margin,turn,zoom,original,1,ink);
   byte[] d=Capt.descriptor(p);
   check(d.length==68 && d[12]==p.code && Capt.word(d,34)*8==p.w && Capt.word(d,36)==p.h);
   check(Capt.word(d,38)==p.w && Capt.word(d,40)==p.h && p.w<=5120 && p.w%8==0);
   check(d[16]==d[17] && d[17]==d[18] && d[18]==d[19]);
   for(int[] page:new int[][]{{595,842},{842,595},{1080,2400},{2480,3508},{960,540},{300,300},{612,792},{3200,1800}}){
    int w=page[0],h=page[1];boolean rot=Math.abs(p.angle(w,h))==90;
    double factor=p.factor(w,h,false),edge=margin*600/25.4;
    check((rot?h:w)*factor+2*edge<=p.w+.001);
    check((rot?w:h)*factor+2*edge<=p.h+.001);
    if(original)check(factor<=600./72+.0001);
    cases++;
   }
  }
  for(int k=0;k<5;k++)for(int a=0;a<9;a++)for(int t=0;t<5;t++)
  for(int[] margins:new int[][]{{6,7,15,25},{50,6,6,50},{50,50,50,50},{0,200,50,8}})
  for(int[] content:new int[][]{{595,842},{842,595},{720,720},{3000,1200}}){
   Paper p=new Paper(k,margins,t,100,false,1,0,true,a);
   int x=content[0],y=content[1];
   float factor=p.factor(x,y,true);
   boolean rot=Math.abs(p.angle(x,y))==90;
   float w=(rot?y:x)*factor,h=(rot?x:y)*factor;
   float left=p.centerX(w)-w/2,top=p.centerY(h)-h/2;
   check(left>=p.inset(0)-.001 && left+w<=p.w-p.inset(2)+.001);
   check(top>=p.inset(1)-.001 && top+h<=p.h-p.inset(3)+.001);
   if(a==0)check(Math.abs(left-p.inset(0))<.001&&Math.abs(top-p.inset(1))<.001);
   check(p.edges[0]>=6&&p.edges[1]<=50);
   cases++;
  }
  System.out.println("PASS "+cases+" layouts incl. large system PDF and 5 paper descriptors");
 }
}

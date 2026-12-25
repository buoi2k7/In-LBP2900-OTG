package vn.innet.usb;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import java.util.function.IntConsumer;
import static vn.innet.usb.Home.*;

final class Editor {
 static final String[] names={"Khổ giấy","Căn lề","Bản in"};
 static final String[] sideNames={"Trái","Trên","Phải","Dưới"};
 static final String[] align={"Trên trái","Trên giữa","Trên phải","Giữa trái","Chính giữa","Giữa phải","Dưới trái","Dưới giữa","Dưới phải"};
 final Home a;final Dialog dialog;
 PageView page;
 LinearLayout panel;ScrollView scroller;
 TextView caption,number,prev,next,hint;
 TextView[] sides=new TextView[4],tabs=new TextView[3];
 int[] edges;int paper,turn,zoom,tone,style,anchor,tab=-1;
 boolean fit,trim;
 Editor(Home h){
  a=h;dialog=new Dialog(h,android.R.style.Theme_Material_Light_NoActionBar);
  edges=h.edges.clone();paper=h.paper;turn=h.turn;zoom=h.zoom;tone=h.tone;style=h.style;anchor=h.anchor;fit=h.fit;trim=h.trim;
 }
 Paper draft(){return new Paper(paper,edges,turn,zoom,!fit&&!a.photo,style,tone,trim,anchor);}
 void apply(){
  if(!a.canEdit())return;
  a.edges=edges.clone();a.paper=paper;a.turn=turn;a.zoom=zoom;a.tone=tone;a.style=style;
  a.anchor=anchor;a.fit=fit;a.trim=trim;
  a.save();dialog.dismiss();
 }
 TextView button(LinearLayout row,String text,int w,int gap,View.OnClickListener fn){
  TextView v=a.add(row,a.btn(text,GREEN,WASH,fn),w,-2,gap,w==0?1:0);a.pad(v,4,8);return v;
 }
 void open(int first){
  LinearLayout root=a.box(false);root.setBackgroundColor(BG);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  LinearLayout bar=a.full(root,a.box(true),0);a.pad(bar,10,6);
  button(bar,"Hủy",56,0,v->dialog.dismiss()).setBackgroundColor(BG);
  caption=a.add(bar,a.label("",15,INK,true),0,-2,0,1);caption.setGravity(Gravity.CENTER);
  TextView done=button(bar,"Áp dụng",82,0,v->apply());done.setBackground(a.bg(GREEN,12));done.setTextColor(WHITE);
  page=a.add(root,new PageView(a,true),-1,0,0,1);page.setBackgroundColor(0xffdce6e5);
  page.edit=this::change;
  LinearLayout nav=a.full(root,a.box(true),0);a.pad(nav,10,4);
  prev=button(nav,"‹",44,0,v->a.jump(-1));prev.setTextSize(20);prev.setContentDescription("Trang trước");
  number=a.add(nav,a.label("",14,INK,true),0,-2,0,1);number.setGravity(Gravity.CENTER);
  next=button(nav,"›",44,0,v->a.jump(1));next.setTextSize(20);next.setContentDescription("Trang sau");
  button(nav,"−",42,8,v->zoom(.72f)).setContentDescription("Thu nhỏ");
  button(nav,"Vừa",52,4,v->page.reset()).setContentDescription("Xem cả tờ");
  button(nav,"+",42,4,v->zoom(1.4f)).setContentDescription("Phóng to");
  hint=a.full(root,a.label("",12,MUTE,false),2);hint.setGravity(Gravity.CENTER);a.pad(hint,8,2);
  LinearLayout nav2=a.full(root,a.box(true),0);a.pad(nav2,10,7);
  for(int i=0;i<3;i++){int k=i;tabs[i]=button(nav2,names[i],0,i==0?0:5,v->select(tab==k?-1:k));}
  scroller=a.full(root,new ScrollView(a){
   protected void onMeasure(int w,int h){
    int cap=Math.min(MeasureSpec.getSize(h),Math.max(a.dp(96),Math.round(root.getHeight()*.36f)));
    if(root.getHeight()==0)cap=Math.min(MeasureSpec.getSize(h),Math.round(a.getResources().getDisplayMetrics().heightPixels*.36f));
    super.onMeasure(w,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST));
   }
  },0);scroller.setBackgroundColor(WHITE);
  panel=a.box(false);a.pad(panel,12,8);scroller.addView(panel);
  dialog.setContentView(root);
  dialog.setOnDismissListener(d->a.editor=null);
  dialog.show();
  dialog.getWindow().setLayout(-1,-1);
  select(first);
 }
 void zoom(float factor){page.magnify(factor,page.getWidth()/2f,page.getHeight()/2f);}
 void showPage(){
  Paper p=draft();caption.setText(p.name());number.setText((a.page+1)+" / "+a.count);
  prev.setEnabled(a.page>0);next.setEnabled(a.page+1<a.count);
  prev.setAlpha(prev.isEnabled()?1:.38f);next.setAlpha(next.isEnabled()?1:.38f);
  page.show(a.thumb,p,tab==1);
  if(tab==1)for(int i=0;i<4;i++)sides[i].setText(""+edges[i]);
 }
 void select(int k){
  tab=k;panel.removeAllViews();
  for(int i=0;i<3;i++){tabs[i].setBackground(a.bg(k==i?GREEN:WASH,12));tabs[i].setTextColor(k==i?WHITE:GREEN);}
  hint.setText(k==1?"Kéo chấm xanh hoặc chạm số để nhập lề 6–50 mm":k<0?"Chụm hai ngón để thu phóng  ·  Chạm đúp để xem gần":"Chạm lại mục đang chọn để xem toàn trang");
  if(k==0)paperPanel();
  if(k==1)margins();
  if(k==2)ink();
  scroller.setVisibility(k<0?View.GONE:View.VISIBLE);
  scroller.post(()->scroller.scrollTo(0,0));showPage();
 }
 void choice(String title,String[] options,int current,IntConsumer receive){
  LinearLayout row=a.full(panel,a.box(true),4);
  a.add(row,a.label(title,14,INK,true),0,-2,0,.85f);
  TextView pick=button(row,options[current]+"   ▾",0,4,null);
  pick.setOnClickListener(v->new AlertDialog.Builder(a).setTitle(title)
   .setSingleChoiceItems(options,currentIndex(pick,options),(d,i)->{
    pick.setText(options[i]+"   ▾");receive.accept(i);showPage();d.dismiss();
   }).setNegativeButton("Hủy",null).show());
 }
 int currentIndex(TextView pick,String[] values){
  for(int i=0;i<values.length;i++)if(pick.getText().toString().equals(values[i]+"   ▾"))return i;
  return -1;
 }
 void slider(String title,int min,int max,int value,String unit,IntConsumer receive){
  TextView val=a.full(panel,a.label(title+"    "+value+unit,15,INK,true),10);
  SeekBar bar=a.add(panel,new SeekBar(a),-1,44,0,0);bar.setMax(max-min);bar.setProgress(value-min);
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar b,int n,boolean user){val.setText(title+"    "+(n+min)+unit);receive.accept(n+min);showPage();}
   public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
  });
 }
 void paperPanel(){
  choice("Giấy trong khay",Paper.names,paper,i->paper=i);
  if(a.file!=null){
   choice("Hướng nội dung",Paper.turns,turn,i->turn=i);
   if(!a.photo)choice("Tỉ lệ",new String[]{"Vừa trang","Tối đa cỡ gốc"},fit?0:1,i->fit=i==0);
   slider("Cỡ trong vùng in",50,100,zoom,"%",i->zoom=i);
  }else a.full(panel,a.label("Chọn tài liệu để xoay và thu nhỏ. Trang thử giữ kích thước thật của thước đo.",14,MUTE,false),14);
  a.full(panel,a.btn("Khôi phục mặc định",GREEN,BG,v->{
   paper=turn=tone=0;Arrays.fill(edges,7);zoom=100;fit=true;style=1;anchor=4;trim=false;select(0);
  }),10);
 }
 void ink(){
  choice("Chế độ",new String[]{"Chữ nét","Chữ và ảnh"},style,i->style=i);
  slider("Độ đậm",-4,4,tone,"",i->tone=i);
  a.full(panel,a.label("Dùng Chữ và ảnh cho biểu đồ và vùng xám. Kéo sang phải để chữ đậm hơn. Sắc độ trên màn hình chỉ là ước lượng.",14,MUTE,false),4);
  a.full(panel,a.btn("Đặt độ đậm về 0",GREEN,BG,v->{tone=0;select(2);}),10);
 }
 void change(int i,int value){
  edges[i]=Math.max(Paper.MIN,Math.min(Paper.MAX,value));showPage();
 }
 void type(int i){
  EditText field=new EditText(a);field.setInputType(InputType.TYPE_CLASS_NUMBER);field.setText(""+edges[i]);field.selectAll();
  field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});
  LinearLayout wrap=a.box(false);a.pad(wrap,22,8);a.full(wrap,field,0);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Lề "+sideNames[i].toLowerCase(Locale.ROOT)+" (mm)")
    .setMessage("Nhập từ 6 đến 50 mm").setView(wrap).setNegativeButton("Hủy",null).setPositiveButton("Đặt",null).create();
  d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);d.show();field.requestFocus();
  d.getButton(-1).setOnClickListener(v->{
   int n=0;try{n=Integer.parseInt(field.getText().toString());}catch(NumberFormatException ignored){}
   if(n<6||n>50){field.setError("Nhập từ 6 đến 50");return;}change(i,n);d.dismiss();
  });
 }
 void margins(){
  LinearLayout presets=a.full(panel,a.box(true),0);
  button(presets,"Sát mép",0,0,v->{Arrays.fill(edges,6);showPage();});
  button(presets,"Đều 10 mm",0,5,v->{Arrays.fill(edges,10);showPage();});
  button(presets,"Đóng gáy",0,5,v->{edges=new int[]{25,15,12,15};showPage();});
  for(int j=0;j<2;j++){
   LinearLayout line=a.full(panel,a.box(true),7);
   for(int col=0;col<2;col++){
    final int i=j+col*2;
    LinearLayout item=a.add(line,a.box(true),0,-2,col*8,1);item.setBackground(a.bg(BG,11));
    TextView label=a.add(item,a.label(sideNames[i],14,INK,true),0,-2,0,1);label.setGravity(Gravity.CENTER);
    label.setOnClickListener(v->type(i));
    button(item,"−",36,0,v->change(i,edges[i]-1)).setContentDescription("Giảm lề "+sideNames[i]);
    sides[i]=button(item,"",42,0,v->type(i));sides[i].setTextSize(17);sides[i].setBackgroundColor(BG);
    sides[i].setContentDescription("Nhập lề "+sideNames[i]);
    button(item,"+",36,0,v->change(i,edges[i]+1)).setContentDescription("Tăng lề "+sideNames[i]);
   }
  }
  if(a.file!=null){
   choice("Căn nội dung",align,anchor,i->anchor=i);
   CheckBox cb=a.full(panel,new CheckBox(a),2);cb.setText("Bỏ khoảng trắng quanh nội dung");cb.setTextColor(INK);cb.setChecked(trim);
   cb.setOnCheckedChangeListener((v,on)->{trim=on;showPage();});
   a.full(panel,a.label("Áp dụng cho tệp này. Xem lại các trang có chữ mờ hoặc số trang ở sát mép.",13,MUTE,false),1);
  }else a.full(panel,a.label("Đường đứt là giới hạn nội dung. Chọn tệp để căn vị trí và bỏ khoảng trắng gốc.",14,MUTE,false),10);
 }
}

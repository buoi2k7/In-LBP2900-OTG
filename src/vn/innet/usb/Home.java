package vn.innet.usb;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.usb.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.text.method.DigitsKeyListener;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class Home extends Activity {
 static final int INK=0xff152e30, GREEN=0xff00695e, MUTE=0xff53686a, WHITE=-1, WASH=0xffe2f3ed, BG=0xfff3f6f5, LINE=0xffe3eae8;
 static final String PERMIT="vn.innet.usb.PERMIT";
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 SharedPreferences prefs;
 TextView status,detail,usbBtn,filename,position,print,copiesView,back,next,heading,options;
 PageView preview;Editor editor;EditText range;ScrollView scroll;LinearLayout body;LinearLayout segment;
 File file;String name="Trang in thử";int page=0,count=1,copies=1,style,tone,revision;
 int paper,turn,zoom,anchor;
 int[] edges;boolean trim;
 static int[] readEdges(SharedPreferences p){
  int[] e=new int[4];for(int i=0;i<4;i++)e[i]=p.getInt("side"+i,p.getInt("edge",7));return e;
 }TextView media,lastJob;CheckBox reverse;LinearLayout selection;
 boolean fit,photo=false,loading=false,asking=false; Usb.Run run;
 Sheet.Frame thumb;String checkedDevice="";
 int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(radius));d.setColor(color);return d;}
 void pad(View v,int h,int y){v.setPadding(dp(h),dp(y),dp(h),dp(y));}
 LinearLayout box(boolean row){LinearLayout v=new LinearLayout(this);v.setOrientation(row?0:1);v.setGravity(row?Gravity.CENTER_VERTICAL:Gravity.START);return v;}
 <T extends View>T add(LinearLayout l,T v,int w,int h,int gap,float weight){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h),weight);
  if(l.getOrientation()==0)p.leftMargin=dp(gap);else p.topMargin=dp(gap);l.addView(v,p);return v;
 }
 <T extends View>T full(LinearLayout l,T v,int gap){return add(l,v,-1,-2,gap,0);}
 TextView label(String s,int size,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);
  t.setGravity(Gravity.CENTER_VERTICAL);
  if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  return t;
 }
 TextView btn(String s,int fg,int b,View.OnClickListener click){
  TextView t=label(s,14,fg,true);t.setGravity(Gravity.CENTER);pad(t,9,9);t.setMinHeight(dp(43));
  t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),bg(b,12),null));
  t.setOnClickListener(click);return t;
 }
 LinearLayout card(int gap){LinearLayout c=full(body,box(false),gap);c.setBackground(bg(WHITE,20));pad(c,16,15);return c;}
 void tell(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void dialog(String title,String msg){if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Đóng",null).show();}
 void ui(){
  LinearLayout root=box(false);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  scroll=add(root,new ScrollView(this),-1,0,0,1);body=box(false);pad(body,12,8);scroll.addView(body);
  LinearLayout head=full(body,box(true),0);head.setBackground(bg(INK,18));pad(head,12,9);
  ImageView icon=add(head,new ImageView(this),36,36,0,0);icon.setImageResource(getApplicationInfo().icon);
  LinearLayout info=add(head,box(false),0,-2,10,1);
  full(info,label("In LBP2900",17,WHITE,true),0);
  status=full(info,label("",13,WHITE,true),4);
  usbBtn=add(head,btn("Tìm lại",INK,WASH,v->connect()),-2,-2,4,0);
  add(head,btn("?",WHITE,0xff29484a,v->help()),43,43,7,0).setContentDescription("Hướng dẫn");
  detail=label("",13,MUTE,false);head.setOnClickListener(v->dialog("Canon LBP2900",detail.getText().toString()));
  LinearLayout row=full(body,box(true),9);pad(row,4,2);
  LinearLayout title=add(row,box(false),0,-2,0,1);
  filename=full(title,label(name,16,INK,true),0);filename.setSingleLine(true);filename.setEllipsize(TextUtils.TruncateAt.MIDDLE);
  media=full(title,label("",13,MUTE,false),4);
  add(row,btn("Chọn tệp",WHITE,GREEN,v->pick()),-2,-2,8,0);
  int height=Math.min(560,Math.max(260,Math.round(getResources().getConfiguration().screenHeightDp*.40f)));
  preview=add(body,new PageView(this,false),-1,height,8,0);
  preview.setBackground(bg(0xffdce6e5,15));preview.setContentDescription("Phóng to bố cục trang");preview.setOnClickListener(v->edit(-1));
  LinearLayout nav=full(body,box(true),6);
  back=add(nav,btn("‹",GREEN,WHITE,v->jump(-1)),46,44,0,0);back.setTextSize(22);back.setContentDescription("Trang trước");
  position=add(nav,label("",14,INK,true),0,-2,0,1);position.setGravity(Gravity.CENTER);
  next=add(nav,btn("›",GREEN,WHITE,v->jump(1)),46,44,0,0);next.setTextSize(22);next.setContentDescription("Trang sau");
  add(nav,btn("Xem lớn",GREEN,WHITE,v->edit(-1)),-2,-2,10,0);
  LinearLayout actions=full(body,box(true),8);
  for(int i=0;i<3;i++){
   int tab=i;TextView action=add(actions,btn(Editor.names[i],GREEN,WASH,v->edit(tab)),0,-2,i==0?0:6,1);pad(action,3,12);
  }
  LinearLayout panel=card(10);pad(panel,14,9);
  options=full(panel,label("",13,MUTE,false),0);options.setOnClickListener(v->edit(1));
  LinearLayout row2=full(panel,box(true),8);
  add(row2,label("Số bản",16,INK,true),0,-2,0,1);
  add(row2,btn("−",GREEN,WASH,v->change(-1)),44,43,0,0).setTextSize(18);
  copiesView=add(row2,label("1",17,INK,true),45,-2,0,0);copiesView.setGravity(Gravity.CENTER);
  add(row2,btn("+",GREEN,WASH,v->change(1)),44,43,0,0).setTextSize(18);
  range=full(panel,new EditText(this),8);range.setHint("Tất cả trang hoặc 1-3,5");range.setTextSize(15);range.setSingleLine();
  range.setKeyListener(DigitsKeyListener.getInstance("0123456789,- "));range.setTextColor(INK);range.setHintTextColor(MUTE);
  selection=full(panel,box(false),0);
  LinearLayout sel=full(selection,box(true),2);
  add(sel,btn("Tất cả",GREEN,BG,v->{if(canEdit())range.setText("");}),0,-2,0,1);
  add(sel,btn("Trang này",GREEN,BG,v->{if(canEdit())range.setText(""+(page+1));}),0,-2,4,1);
  add(sel,btn("Lẻ",GREEN,BG,v->parity(1)),0,-2,4,1);
  add(sel,btn("Chẵn",GREEN,BG,v->parity(0)),0,-2,4,1);
  reverse=full(selection,new CheckBox(this),2);reverse.setText("In từ trang cuối về đầu");reverse.setTextColor(INK);
  range.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence t,int i,int j,int k){}
   public void onTextChanged(CharSequence t,int i,int j,int k){}
   public void afterTextChanged(Editable t){summary();}
  });
  segment=full(panel,box(true),12);segment.setBackground(bg(BG,13));pad(segment,4,4);
  for(int i=0;i<2;i++){final int s=i;add(segment,btn(i==0?"Chữ nét":"Chữ và ảnh",INK,BG,v->{if(canEdit()){style=s;save();render();}}),0,-2,0,1);}
  lastJob=full(body,label("",13,MUTE,false),14);
  full(body,btn("Công cụ",GREEN,BG,v->tools()),8);
  LinearLayout dock=full(root,box(false),0);dock.setBackground(bg(WHITE,0));pad(dock,16,10);
  heading=full(dock,label("",13,MUTE,false),0);heading.setGravity(Gravity.CENTER);
  print=full(dock,btn("In qua USB",WHITE,GREEN,v->startPrint()),7);print.setMinHeight(dp(50));print.setTextSize(17);
  setContentView(root);save();
 }
 void tools(){
  new AlertDialog.Builder(this).setTitle("Công cụ").setItems(new String[]{"Trang in thử","Kiểm tra xử lý (không gửi ra máy in)"},(d,k)->{
   if(k==1)test();else if(canEdit())select(null,"Trang in thử");
  }).show();
 }
 void duplex(List<Integer> pages){
  List<Integer> front=new ArrayList<>(),rear=new ArrayList<>();
  for(int i=0;i<pages.size();i++)(i%2==0?front:rear).add(pages.get(i));
  Collections.reverse(rear);File f=file;
  execute(front,()->{
   ImageView guide=new ImageView(this);guide.setImageResource(getResources().getIdentifier("flip","drawable",getPackageName()));
   guide.setAdjustViewBounds(true);guide.setMaxHeight(dp(150));
   new AlertDialog.Builder(this).setTitle("Đảo giấy để in mặt sau").setView(guide).setCancelable(false)
    .setMessage((pages.size()%2==1?"Lấy tờ TRÊN CÙNG ra để riêng (tờ này không có mặt sau).\n":"")+"Lấy cả xấp, giữ nguyên thứ tự, đặt lại vào khay với mặt đã in ÚP XUỐNG, mặt trắng ngửa lên.")
    .setNegativeButton("Bỏ mặt sau",null)
    .setPositiveButton("In mặt sau",(d,i)->{if(f==file)execute(rear,null);else tell("Tài liệu đã đổi, hãy in lại.");}).show();
  });
 }
 boolean canEdit(){if(run!=null || loading){tell("Chờ tác vụ hiện tại hoàn tất.");return false;}return true;}
 void parity(int n){
  if(!canEdit())return;
  StringBuilder b=new StringBuilder();
  for(int j=n==1?1:2;j<=count&&j<=1000;j+=2){if(b.length()>0)b.append(',');b.append(j);}
  if(count>1000){tell("Chọn tối đa 500 trang bằng khoảng trang.");return;}
  range.setText(b.toString());
 }
 void summary(){
  if(print==null||run!=null||loading)return;
  try{int total=Plan.pages(range.getText().toString(),count,copies).size()*copies;
   print.setText("In qua USB   ·   "+total+" tờ");
  }catch(IllegalArgumentException ex){print.setText("Kiểm tra số trang và số bản");}
 }
 void save(){summary();
  SharedPreferences.Editor changes=prefs.edit();
  for(int i=0;i<4;i++)changes.putInt("side"+i,edges[i]);
  changes.putInt("mode",style).putInt("tone",tone).putBoolean("fit11",fit).putInt("paper",paper).putInt("anchor",anchor).putInt("turn",turn).putInt("zoom",zoom).apply();
  for(int i=0;i<2;i++){TextView b=(TextView)segment.getChildAt(i);b.setTextColor(style==i?WHITE:MUTE);b.setBackground(bg(style==i?GREEN:BG,10));}
  media.setText(config().name());
  options.setText("Lề "+config().margins()+"    ·    "+zoom+"%    ·    Đậm "+(tone>0?"+":"")+tone);
  preview.show(thumb,config(),false);
  if(run==null)heading.setText(file==null?"Trang đo · Dùng giấy trắng mới":style==0?"Chữ đen rõ nét · Có thể mất mảng xám nhạt":"Giữ sắc độ ảnh, biểu đồ và chữ");
 }
 void change(int n){if(!canEdit())return;copies=Math.max(1,Math.min(99,copies+n));copiesView.setText(""+copies);summary();}
 Paper config(){return new Paper(paper,edges,turn,zoom,!fit&&!photo,style,tone,trim,anchor);}
 void edit(int tab){if(canEdit()&&thumb!=null&&editor==null){editor=new Editor(this);editor.open(tab);}}
 void help(){
  new AlertDialog.Builder(this).setTitle("In LBP2900  ·  1.2")
  .setMessage("1. Bật máy, cắm cáp OTG và cho phép truy cập. Bấm Kiểm tra để đọc phản hồi máy in.\n\n2. Chọn PDF, ảnh hoặc Office. Nếu tệp bị ẩn, chọn Tất cả tệp. Kiểm tra bố cục sau khi chuyển đổi. Chọn khổ giấy đúng với giấy trong khay.\n\n3. Muốn in từ ứng dụng khác, bật dịch vụ In LBP2900 trong Cài đặt in. Cấp quyền USB tại đây trước, sau đó chọn In hệ thống trong ứng dụng nguồn. Xem kết quả lần in gần nhất ở cuối trang.\n\nChạm tờ giấy để phóng to. Kéo chấm xanh trong Căn lề hoặc nhập mm cho từng cạnh. Viền đen và nét đứt chỉ hiện khi xem. Bỏ khoảng trắng chỉ áp dụng cho tệp đang mở.\n\nTrang đo giữ đúng độ dài ghi dưới thước. Dùng giấy trắng mới để kiểm tra. Giữ cáp kết nối đến khi máy nhả giấy.\n\nGPLv3 • Hi-SCoA © Alexey Galakhov qua ohmycapT. CAPT và LibreOfficeKit dựa trên alcovaibe/capt-usb-print. Giấy phép trong assets/office-licenses. Ứng dụng độc lập.")
  .setNeutralButton("Cài đặt in",(d,i)->{try{startActivity(new Intent(Settings.ACTION_PRINT_SETTINGS));}catch(Exception e){tell("Tìm mục In trong Cài đặt Android.");}})
  .setPositiveButton("Đóng",null).show();
 }
 void pick(){
  if(!canEdit())return;
  new AlertDialog.Builder(this).setTitle("Mở tài liệu").setItems(new String[]{"PDF","PowerPoint, Word, Excel","Hình ảnh","Tất cả tệp · kể cả tệp bị ẩn","Chọn bằng ứng dụng khác"},(d,k)->{
   Intent i=new Intent(k==4?Intent.ACTION_GET_CONTENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
    .setType(k==0?"application/pdf":k==2?"image/*":"*/*");
   try{startActivityForResult(k==4?Intent.createChooser(i,"Chọn ứng dụng"):i,10);}
   catch(Exception e){tell("Mở tệp trong Quản lý tệp rồi chia sẻ đến In LBP2900.");}
  }).show();
 }
 protected void onActivityResult(int code,int result,Intent i){super.onActivityResult(code,result,i);if(code==10&&result==RESULT_OK&&i!=null)open(incoming(i));}
 void open(Uri uri){
  if(uri==null||!"content".equals(uri.getScheme())){tell("Mở lại tệp từ mục Tải xuống.");return;}if(!canEdit())return;
  loading=true;heading.setText("Đang mở tài liệu…");
  worker.execute(()->{
   try{
    String n=uri.getLastPathSegment()==null?"Tài liệu":uri.getLastPathSegment();
    try(android.database.Cursor r=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
     if(r!=null&&r.moveToFirst()&&r.getString(0)!=null)n=r.getString(0);
    }catch(Exception ignored){}
    final String title=n;
    File f=Usb.copy(this,getContentResolver().openInputStream(uri));if(isDestroyed()){f.delete();return;}
    try{
     String ext=OfficeWorker.detect(f,title);
     if(!ext.isEmpty())runOnUiThread(()->heading.setText("Đang chuyển "+ext.toUpperCase(Locale.ROOT)+" sang PDF…"));
     OfficeWorker.convert(getApplicationContext(),f,ext);
    }catch(Exception e){f.delete();throw e;}
    runOnUiThread(()->{loading=false;select(f,title);});
   }catch(Exception e){runOnUiThread(()->{loading=false;save();dialog("Không mở được tệp",e.getMessage());});}
  });
 }
 void select(File f,String title){
  loading=true;int token=++revision;
  worker.execute(()->{
   try(Sheet s=new Sheet(f)){
    Sheet.Frame b=s.preview(0);int pages=s.count;boolean img=s.image!=null;
    runOnUiThread(()->{
     if(isDestroyed()||token!=revision){if(f!=null)f.delete();return;}
     if(file!=null)file.delete();file=f;name=title;count=pages;photo=img;loading=false;page=0;
     trim=false;copies=1;copiesView.setText("1");range.setText("");range.setVisibility(count==1?View.GONE:View.VISIBLE);selection.setVisibility(range.getVisibility());reverse.setChecked(false);
     filename.setText(name);update(b);save();scroll.smoothScrollTo(0,0);
    });
   }catch(Exception|OutOfMemoryError e){
    if(f!=null)f.delete();runOnUiThread(()->{loading=false;save();dialog("Không đọc được tài liệu","Kiểm tra tệp, mật khẩu PDF hoặc kích thước ảnh.");});
   }
  });
 }
 void update(Sheet.Frame b){
  thumb=b;preview.show(b,config(),false);if(editor!=null)editor.showPage();position.setText("Trang "+(page+1)+" / "+count);
  back.setAlpha(page>0?1:.35f);next.setAlpha(page+1<count?1:.35f);
 }
 void render(){
  int token=++revision,index=page;File f=file;loading=true;
  worker.execute(()->{
   try(Sheet s=new Sheet(f)){Sheet.Frame b=s.preview(index);runOnUiThread(()->{if(token==revision){loading=false;update(b);summary();}});}
   catch(Exception|OutOfMemoryError e){runOnUiThread(()->{if(token==revision){loading=false;thumb=null;preview.show(null,config(),false);if(editor!=null)editor.dialog.dismiss();dialog("Lỗi","Không hiển thị được trang.");}});}
  });
 }
 void jump(int delta){if(canEdit()&&page+delta>=0&&page+delta<count){page+=delta;render();}}
 void test(){
  if(!canEdit())return;
  loading=true;File f=file;int idx=page,m=style,t=tone;Paper scale=config();
  heading.setText("Kiểm tra trang "+(idx+1)+"…");
  worker.execute(()->{
   String msg;
   try(Sheet s=new Sheet(f)){
    long bytes=0;List<byte[]> bands=s.prepare(idx,scale);for(byte[] b:bands)bytes+=b.length;
    msg="Đã xử lý trang "+(idx+1)+" ở "+scale.w+" × "+scale.h+" điểm.\n"+bands.size()+" dải Hi-SCoA · "+bytes+" byte.\n\nChưa gửi lệnh USB. Cần in trên giấy để kiểm tra độ nét.";
   }catch(Exception|OutOfMemoryError e){msg="Không xử lý được trang. "+e.getMessage();}
   final String result=msg;runOnUiThread(()->{loading=false;save();dialog("Kiểm tra xử lý",result);});
  });
 }
 void refresh(){
  UsbDevice d=Usb.find(this);boolean granted=d!=null && Usb.manager(this).hasPermission(d);
  boolean ready=granted&&checkedDevice.equals(d.getDeviceName());
  status.setText(d==null?"●  Chưa kết nối":!granted?"●  Chờ cấp quyền":ready?"●  Máy in sẵn sàng":"●  Đã nhận USB");
  status.setTextColor(granted?0xff92eed0:0xffffd291);
  detail.setText(d==null?"Bật máy in và cắm cáp USB qua đầu chuyển OTG.":!granted?"Cho phép In LBP2900 truy cập máy in.":"USB  •  04A9:2676  •  CAPT hai chiều");
  usbBtn.setText(d==null?"Tìm lại":!granted?"Cho phép":"Kiểm tra");
 }
 void connect(){
  if(run!=null)return;
  UsbDevice d=Usb.find(this);refresh();
  if(d==null){
   StringBuilder ids=new StringBuilder();
   for(UsbDevice u:Usb.manager(this).getDeviceList().values())ids.append(String.format(Locale.ROOT,"\nUSB  %04X:%04X",u.getVendorId(),u.getProductId()));
   dialog("Chưa thấy Canon LBP2900",ids.length()==0?"Android chưa nhận thiết bị USB. Bật máy in, rút và cắm lại cáp OTG. Thử đầu chuyển với chuột USB.":"Chỉ cắm một LBP2900 có mã 04A9:2676. Thiết bị đang thấy"+ids);return;
  }
  if(!Usb.manager(this).hasPermission(d)){
   if(asking)return;
   asking=true;
   PendingIntent pi=PendingIntent.getBroadcast(this,9,new Intent(PERMIT).setPackage(getPackageName()),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Usb.manager(this).requestPermission(d,pi);return;
  }
  status.setText("●  Đang đọc CAPT…");usbBtn.setEnabled(false);
  worker.execute(()->{
   try(Usb u=new Usb(this)){
    Capt driver=new Capt(u,s->{});driver.info();driver.idle();
    runOnUiThread(()->{checkedDevice=d.getDeviceName();refresh();tell("Máy in đã phản hồi CAPT.");});
   }catch(Exception e){runOnUiThread(()->{checkedDevice="";refresh();dialog("Kiểm tra USB",e.getMessage());});}
   finally{runOnUiThread(()->usbBtn.setEnabled(true));}
  });
 }
 final BroadcastReceiver receiver=new BroadcastReceiver(){
  public void onReceive(Context c,Intent i){
   asking=false;checkedDevice="";refresh();
   if(PERMIT.equals(i.getAction())){
    UsbDevice d=Usb.find(c);if(d!=null&&Usb.manager(c).hasPermission(d))connect();else tell("Chưa được cấp quyền USB.");
   }
  }
 };
 void startPrint(){
  if(run!=null){run.stop=true;print.setText("Đang dừng sau tờ hiện tại…");return;}
  if(!canEdit()||thumb==null)return;
  if(Usb.busy.get()){tell("Chờ kết nối USB hoàn tất.");return;}
  UsbDevice d=Usb.find(this);
  if(d==null||!Usb.manager(this).hasPermission(d)){connect();return;}
  List<Integer> pages;
  try{pages=Plan.pages(range.getText().toString(),count,copies);}
  catch(IllegalArgumentException e){dialog("Kiểm tra số trang","Nhập trang từ 1 đến "+count+" theo mẫu 1-3,5. Mỗi lệnh tối đa 500 tờ.");return;}
  if(reverse.isChecked())Collections.reverse(pages);
  List<Integer> ordered=new ArrayList<>(pages);if(reverse.isChecked())Collections.reverse(ordered);
  String msg=name+"\n"+pages.size()+" trang × "+copies+" bản  ·  "+Paper.names[paper]+"\n"+(style==0?"Chữ nét":"Chữ và ảnh")+"  ·  "+(file==null?"Thước chuẩn":config().scaleText())+"\n\nGiữ ứng dụng mở và cắm cáp đến khi máy nhả giấy.";
  AlertDialog.Builder ask=new AlertDialog.Builder(this).setTitle("In "+pages.size()*copies+" tờ?").setMessage(msg).setNegativeButton("Hủy",null)
   .setPositiveButton("In 1 mặt",(x,i)->execute(pages,null));
  if(copies==1&&ordered.size()>1)ask.setNeutralButton("In 2 mặt",(x,i)->duplex(ordered));
  ask.show();
 }
 void execute(List<Integer> pages,Runnable then){
  if(!canEdit())return;
  Usb.Run task=new Usb.Run();run=task;File f=file;int n=copies,m=style,t=tone;Paper scale=config();
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);print.setText("Dừng sau tờ hiện tại");
  for(int i=0;i<2;i++)segment.getChildAt(i).setEnabled(false);
  range.setEnabled(false);reverse.setEnabled(false);
  worker.execute(()->{
   String result;boolean done=false;
   try{
    task.print(this,f,pages,n,scale,s->runOnUiThread(()->heading.setText(s)));
    done=!task.stop&&task.confirmed==pages.size()*n;
    result=(task.stop?"Đã dừng. ":"")+"Máy in xác nhận "+task.confirmed+" tờ.";
   }catch(Exception|OutOfMemoryError e){result="Chưa hoàn tất. "+e.getMessage();}
   String message=result;boolean ok=done;
   runOnUiThread(()->{
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);run=null;
    range.setEnabled(true);reverse.setEnabled(true);for(int i=0;i<2;i++)segment.getChildAt(i).setEnabled(true);
    print.setText("In qua USB");checkedDevice="";refresh();save();if(ok&&then!=null)then.run();else dialog("Kết quả in",message);
   });
  });
 }
 Uri incoming(Intent i){
  Object data=i.getParcelableExtra(Intent.EXTRA_STREAM);
  if(data instanceof Uri)return (Uri)data;
  if(i.getData()!=null)return i.getData();
  ClipData clip=i.getClipData();return clip==null||clip.getItemCount()==0?null:clip.getItemAt(0).getUri();
 }
 void handle(Intent i){
  Uri uri=Intent.ACTION_SEND.equals(i.getAction())||Intent.ACTION_VIEW.equals(i.getAction())?incoming(i):null;
  if(uri!=null)open(uri);
  else if(Intent.ACTION_SEND.equals(i.getAction())||Intent.ACTION_VIEW.equals(i.getAction()))tell("Chỉ nhận từng tệp PDF hoặc ảnh.");
  if(UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(i.getAction()) && run==null)connect();
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("ink",0);style=prefs.getInt("mode",1);tone=prefs.getInt("tone",0);fit=prefs.getBoolean("fit11",true);paper=prefs.getInt("paper",0);turn=prefs.getInt("turn",0);edges=readEdges(prefs);anchor=prefs.getInt("anchor",4);zoom=prefs.getInt("zoom",100);
  File[] stale=getCacheDir().listFiles((dir,n)->n.startsWith("net-")&&n.endsWith(".job"));
  if(stale!=null)for(File f:stale)if(System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
  ui();IntentFilter filter=new IntentFilter(PERMIT);filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,filter);
  select(null,"Trang in thử");
  Intent intent=getIntent();
  if(Intent.ACTION_SEND.equals(intent.getAction())||Intent.ACTION_VIEW.equals(intent.getAction()))worker.execute(()->runOnUiThread(()->handle(intent)));
  else handle(intent);
 }
 protected void onResume(){super.onResume();refresh();lastJob.setText("In hệ thống  ·  "+prefs.getString("last","Chưa nhận lệnh từ ứng dụng khác."));}
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(editor!=null)editor.dialog.dismiss();handle(i);}
 public void onBackPressed(){if(run==null)super.onBackPressed();else tell("Hãy dừng in trước khi thoát.");}
 protected void onDestroy(){if(editor!=null)editor.dialog.dismiss();unregisterReceiver(receiver);File old=file;if(old!=null)worker.execute(()->old.delete());worker.shutdown();super.onDestroy();}
}

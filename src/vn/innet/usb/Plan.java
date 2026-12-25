package vn.innet.usb;
import java.util.*;
final class Plan{
 static List<Integer> pages(String input,int count,int copies){
  String s=input.trim().replace(" ","").replace('–','-');
  if(s.isEmpty())s="1-"+count;
  LinkedHashSet<Integer> out=new LinkedHashSet<>();
  for(String section:s.split(",",-1)){
   String[] pair=section.split("-",-1);
   if(pair.length>2)throw new IllegalArgumentException();
   int a=Integer.parseInt(pair[0]),b=Integer.parseInt(pair[pair.length-1]);
   if(a<1||b<a||b>count||b-a>=500)throw new IllegalArgumentException();
   for(int i=a;i<=b;i++)out.add(i-1);
   if(out.size()*copies>500)throw new IllegalArgumentException();
  }
  return new ArrayList<>(out);
 }
}

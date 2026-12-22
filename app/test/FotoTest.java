package de.lengenfeld.wetter;
import java.nio.file.*;import java.util.*;
public class FotoTest{public static void main(String[] a)throws Exception{
 String[] o={"München,48.137,11.575","Nürnberg,49.454,11.077","Ingolstadt,48.763,11.425","Augsburg,48.371,10.898","Regensburg,49.019,12.097","Ansbach,49.304,10.572","Eichstätt,48.891,11.184","Donauwörth,48.718,10.780","Nördlingen,48.851,10.488","Dinkelsbühl,49.069,10.320","Rothenburg,49.377,10.179","Schwabach,49.329,11.021","Roth,49.246,11.091","Würzburg,49.793,9.932","Bamberg,49.892,10.887","Stuttgart,48.776,9.177","Berlin,52.519,13.401","Hamburg,53.550,9.993","Köln,50.938,6.957","Frankfurt,50.111,8.682","Dresden,51.050,13.738","Passau,48.574,13.463","Garmisch,47.492,11.096","Dollnstein,48.873,11.074","Wemding,48.874,10.724","Hilpoltstein,49.190,11.191","Salzburg,47.799,13.044","Innsbruck,47.268,11.393","Riva,45.885,10.841","Finale Ligure,44.169,8.343","Paris,48.856,2.352","Lissabon,38.711,-9.137","Prag,50.087,14.421","Windsbach,49.248,10.828","Neumarkt,49.280,11.462","Spalt,49.174,10.926"};
 Path d=Paths.get(a[0]);Files.createDirectories(d);StringBuilder b=new StringBuilder();int n=0;
 for(String s:o){String[] t=s.split(",");long z=System.currentTimeMillis();Ort x=Ort.suche(Double.parseDouble(t[1]),Double.parseDouble(t[2]));List<Foto> f=Foto.suche(x);
  b.append(String.format("%02d %s -> %s %s (%d ms)%n",n,t[0],x.name,x.ids,System.currentTimeMillis()-z));
  int k=0;for(Foto g:f){b.append(String.format("   %.0f %s%n",g.punkte,g.titel));if(k<3)try{Files.write(d.resolve(String.format("%02d_%d.jpg",n,k)),Netz.hole(g.url,8000000));}catch(Exception e){b.append("   !! "+e+"\n");}k++;}n++;}
 Files.write(d.resolve("liste.txt"),b.toString().getBytes("UTF-8"));System.out.println(b);}}

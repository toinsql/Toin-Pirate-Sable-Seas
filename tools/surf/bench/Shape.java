import com.toin.piratesableseas.surf.*;
import java.awt.*; import java.awt.image.*; import java.io.*;
public class Shape { public static void main(String[] a) throws Exception {
 var im=new BufferedImage(1500,900,1); var g=im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
 g.setColor(new Color(20,40,70)); g.fillRect(0,0,1500,900);
 for(int n=0;n<15;n++){ double pose=n*5/14.0; var s=SurfShape.NEAR; int r=s.row(pose); double ox=(n%3)*500+230, oy=(n/3)*175+150, k=62; double H=2,Lb=5-0.2*pose; 
  double px=0,py=0; for(int i=0;i<s.points;i++){ double x=ox-s.back[r+i]*Lb*k*0.6+s.front[r+i]*H*k*0.8, y=oy-s.up[r+i]*H*k*0.8; float f=s.foam[r+i]; g.setColor(new Color(Math.min(1,.2f+f*.8f),Math.min(1,.6f+f*.4f),1f)); if(i>0)g.draw(new java.awt.geom.Line2D.Double(px,py,x,y)); g.fillOval((int)x-2,(int)y-2,4,4); px=x;py=y;}
  g.setColor(Color.WHITE); g.drawString(String.format("%.2f",pose),(int)ox-220,(int)oy-120); }
 javax.imageio.ImageIO.write(im,"png",new File("out/shape.png")); }}

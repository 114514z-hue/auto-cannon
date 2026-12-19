import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

// Offline material and particle atlas builder. No runtime dependencies.
public class Atlas {
    static int n=128;
    static Random random=new Random(15);
    static void rect(Graphics2D g,int c,int x,int y,int w,int h){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
    static void label(Graphics2D g,int c,int x,int y,int size,String text){
        g.setColor(new Color(c));g.setFont(new Font("SansSerif",1,size));g.drawString(text,x,y);
    }
    static void panel(Graphics2D g,int t){
        int ink=0x43525c,white=0xe1e7e8;
        if(t==0){rect(g,0xfafafa,0,0,n,n);return;}
        rect(g,0xb1c0c5,0,0,n,n);
        rect(g,ink,3,3,122,122); rect(g,0xf4f7f5,5,5,118,118);
        rect(g,white,7,8,115,114);
        if(t==1 || t==2){
            rect(g,ink,41,14,46,9);rect(g,0x86969b,45,15,38,4);
            rect(g,0xa4b1b7,14,34,100,2);
            if(t==2){
                rect(g,ink,19,47,90,37);
                label(g,white,26,74,24,"CIWS");
                for(int x=22;x<103;x+=12)rect(g,0xc78124,x,88,8,4);
            } else {
                rect(g,0xa5b4bb,19,47,90,44);rect(g,0xf3f5ef,21,50,86,40);
                rect(g,white,21,50,86,37);
                rect(g,0xd79632,28,57,24,7);
                for(int i=0;i<3;i++)rect(g,ink,28,68+4*i,37-i*6,2);
            }
            rect(g,0x85959c,16,105,96,3);
        }
        if(t==3){
            rect(g,white,0,0,n,n);
            label(g,0x536673,10,73,30,"MK 15");
            rect(g,0x758592,17,82,94,3);
            rect(g,0xc77a2c,18,87,34,5);
            label(g,ink,54,94,10,"PHALANX");
        }
        if(t==4){
            for(int i=0;i<7;i++){
                int y=16+i*13;
                rect(g,ink,15,y,98,10);rect(g,0x8b9da7,15,y,98,5);rect(g,0xd3dcdd,15,y,98,2);
            }
            rect(g,ink,39,110,50,6);
        }
        if(t==5){
            rect(g,ink,15,20,98,85);
            for(int i=0;i<4;i++)rect(g,i==0?0xfcac39:0x97adab,24+22*i,29,14,11);
            rect(g,0x26333d,24,53,80,42);
            for(int i=0;i<5;i++)rect(g,white,31,59+6*i,64-i*9,2);
        }
        if(t==6){
            rect(g,0xced7da,0,0,n,n);
            for(int i=0;i<16;i++)for(int j=0;j<16;j++)rect(g,0xe3e9ea,i*8,j*8,7,7);
            for(int i=0;i<=128;i+=64){rect(g,0xb8c6cc,i,0,1,128);rect(g,0xb8c6cc,0,i,128,1);}
        }
        for(int x:new int[]{10,112})for(int y:new int[]{10,112}){
            rect(g,ink,x,y,6,6);rect(g,0xa8b4b8,x+1,y,4,4);
        }
        if(t==7){
            g.setPaint(new GradientPaint(0,0,new Color(0x84e4ff),58,82,new Color(0x051426)));
            g.fillRect(0,0,n,n);rect(g,0xa1f5fc,24,18,35,11);rect(g,0x47cfcf,14,31,13,8);
            rect(g,0x229bb0,70,110,39,6);
        }
    }
    static double noise(double x,double y){
        return .38*sin(12*x+7*y)*cos(9*y-3*x)+.31*sin(21*x-14*y)*cos(16*y+7*x)+.18*sin(36*x+31*y)*cos(39*y)+.1*sin(87*x-54*y);
    }
    static int clamp(double a){return (int)min(255,max(0,a));}
    public static void main(String[] args)throws Exception{
        BufferedImage paint=new BufferedImage(4*n,2*n,2),fx=new BufferedImage(4*n,2*n,2);
        for(int t=0;t<8;t++){
            int u=t%4*n,v=t/4*n;
            Graphics2D g=paint.createGraphics();g.translate(u,v);panel(g,t);g.dispose();
            for(int i=0;i<n;i++) for(int j=0;j<n;j++){
                double x=(i+.5)/n,y=(j+.5)/n,a=x*2-1,b=y*2-1,d=hypot(a,b),f=noise(a,b);
                int c=paint.getRGB(u+i,v+j);
                int grain=(int)(random.nextGaussian()*2.7+f*3-9*pow(max(abs(a),abs(b)),14));
                paint.setRGB(u+i,v+j,0xff000000|clamp((c>>16&255)+grain)<<16|clamp((c>>8&255)+grain)<<8|clamp((c&255)+grain));
                double alpha=0;int rgb=0xffffff;
                switch(t){
                    case 0 -> {
                        // Shader packs may override the additive blend. Transparent pixels
                        // must have zero coverage even with ordinary alpha composition.
                        alpha=pow(max(0,1-d),3.4);
                    }
                    case 1 -> alpha=min(1,max(0,.91-d+f*.44))*min(1,(1-d)*6);
                    case 2 -> {alpha=abs(a)<.69&&abs(b)<.94?1:0;rgb=abs(b)>.76?0x895628:a<-.32?0xb27d43:a<.12?0xffe795:0xd69b47;}
                    case 3 -> alpha=pow(x,.74)*exp(-b*b*(14-10*x))*min(1,16*(1-x))*min(1,5*(1-abs(b)));
                    case 4,5 -> {
                        double z=t==4?f:noise(-a,b+.7);
                        double width=.115+.48*sin(pow(x,.7)*PI);
                        double k=abs(b+.14*z)/width;
                        alpha=max(0,1-k+z*.72)*pow(1-x,.65)*min(1,x*28)*min(1,(1-x)*15);
                        rgb=0xff0000|clamp(128+152*alpha-75*x)<<8|clamp(210*alpha-70*x);
                    }
                    case 6 -> alpha=max(0,1-abs(b)*2)*min(1,x*6)*min(1,(1-x)*12);
                    case 7 -> alpha=max(0,1-d*1.4+f*.3);
                }
                if(i<2||j<2||i>=n-2||j>=n-2) alpha=0;
                fx.setRGB(u+i,v+j,clamp(255*alpha)<<24|rgb);
            }
        }
        ImageIO.write(paint,"png",new File(args[0],"naval.png"));
        ImageIO.write(fx,"png",new File(args[0],"burst.png"));
    }
}

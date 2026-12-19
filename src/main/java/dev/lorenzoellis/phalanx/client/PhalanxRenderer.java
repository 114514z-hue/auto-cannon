package dev.lorenzoellis.phalanx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.lorenzoellis.phalanx.block.PhalanxBlockEntity;
import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** Mk 15 Phalanx with a rocking radome assembly. Geometry and panel UVs are baked once. */
public final class PhalanxRenderer implements BlockEntityRenderer<PhalanxBlockEntity> {
    static final float TIP = 1.535f;
    private static final RenderType MATERIAL=RenderType.entityCutoutNoCull(new ResourceLocation("phalanx","textures/entity/naval.png"));
    private static final int ICE=0xf7f9f5, PAINT=0xdce3e5, EDGE=0xacbbc1, SHADE=0x8899a1,
        SEAL=0x34414a, GUN=0x222c36, BORE=0x090e15, METAL=0x596975, BRASS=0xe9ad39;
    private record Parts(Mesh base,Mesh hull,Mesh cradle,Mesh rotor) {}
    private static final Parts NEAR=build(2), MID=build(1), FAR=build(0);
    public PhalanxRenderer(Context context) {}

    @Override public void render(PhalanxBlockEntity be,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        Vec3 eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double x=eye.x-be.getBlockPos().getX()-.5,y=eye.y-be.getBlockPos().getY()-1,z=eye.z-be.getBlockPos().getZ()-.5;
        double lod=PhalanxConfig.MODEL_LOD_DISTANCE.get();
        double d2=x*x+y*y+z*z;
        // Keep the full mesh for close inspection. At range retain the panels and silhouette.
        Parts p=d2<Math.min(12*12,lod*lod)?NEAR:d2<lod*lod?MID:FAR;
        VertexConsumer vc=buffers.getBuffer(MATERIAL);
        pose.pushPose();
        pose.translate(.5,0,.5);
        p.base.draw(pose,vc,light);
        pose.mulPose(Axis.YP.rotationDegrees(-be.yaw(partial)));
        p.hull.draw(pose,vc,light);
        pose.translate(0,1.3,0);
        pose.mulPose(Axis.XP.rotationDegrees(-be.elevation(partial)));
        p.cradle.draw(pose,vc,light);
        pose.mulPose(Axis.ZP.rotationDegrees(be.spin(partial)));
        p.rotor.draw(pose,vc,light);
        pose.popPose();
    }

    private static Parts build(int detail) {
        boolean hi=detail==2, mid=detail==1;
        Mesh b=new Mesh(), h=new Mesh(), c=new Mesh(), r=new Mesh();
        int n=hi?24:mid?12:8;
        if(detail==0) {
            b.tube(1,0,0,0,.37,.635,.49,10,EDGE);
            h.tube(1,0,0,.37,.52,.57,.57,10,SHADE);
            h.tube(2,0,.757,-.21,.318,.196,.196,8,EDGE);
            for(int side:new int[]{-1,1}){
                h.prism(0,side*.413,side*.61,EDGE,.48,-.42,.48,.44,1.48,.224,1.48,-.24);
                h.tube(0,1.3,0,side*.351,side*.413,.126,.126,8,METAL);
                h.tube(0,1.3,0,side*.61,side*.64,.15,.15,8,PAINT);
            }
            c.box(-.351,-.14,-.27,.351,.252,.29,EDGE);
            c.tube(1,0,-.008,.252,.319,.387,.387,n,METAL);
            c.dome(12,3);
            c.box(.32,.59,.052,.583,1.029,.26,PAINT);
            c.box(.48,.747,.26,.58,.917,.301,SEAL);
            c.tube(2,0,0,.29,.99,.173,.104,n,METAL);
            r.tube(2,0,0,.99,TIP,.068,.068,6,GUN);
            return new Parts(b.bake(),h.bake(),c.bake(),r.bake());
        }
        // Deck flange, pedestal and slewing ring.
        b.tube(1,0,0,0,.063,.64,.64,n,METAL);
        b.tube(1,0,0,.063,.127,.63,.615,n,EDGE);
        b.tube(1,0,0,.127,.285,.518,.485,n,PAINT);
        b.tube(1,0,0,.285,.325,.555,.555,n,SHADE);
        b.tube(1,0,0,.325,.37,.536,.536,n,SEAL);
        if(hi)for(int i=0;i<16;i++){
            double a=i*Math.PI/8;
            b.tube(1,.567*Math.cos(a),.567*Math.sin(a),.127,.159,.02,.02,6,METAL);
        }
        h.tube(1,0,0,.37,.445,.591,.591,n,EDGE);
        h.box(-.552,.445,-.402,.552,.524,.416,SHADE);
        h.box(-.41,.524,-.34,.41,.565,.321,METAL);
        // Exposed drum, feed hub, guide and two bolted sills.
        h.tube(2,0,.762,-.235,.267,.195,.195,n,SHADE);
        h.tube(2,0,.762,.267,.304,.184,.162,n,EDGE);
        h.tube(2,0,.762,.304,.325,.137,.137,n,METAL);
        h.tube(2,0,.762,.325,.36,.101,.105,n,PAINT);
        h.tube(2,0,.762,.36,.372,.057,.057,n,SEAL);
        h.tube(2,0,.762,.372,.388,.031,.031,8,EDGE);
        h.box(-.329,.565,-.175,-.186,.816,.17,SEAL);
        h.box(.19,.565,-.17,.354,.747,.189,SEAL);
        h.box(-.397,.524,-.432,.397,.756,-.337,EDGE);
        if(hi){
            h.decal(2,-.433,0,.64,-.51,.192,4);
            for(int i=0;i<3;i++)h.tube(2,0,.762,-.19+i*.19,-.16+i*.19,.207,.207,16,METAL);
            for(int i=0;i<6;i++){
                double a=i*Math.PI/3;
                h.tube(2,.116*Math.cos(a),.762+.116*Math.sin(a),.325,.338,.011,.011,6,EDGE);
            }
            h.strut(-.29,.6,.16,-.202,.65,.32,.025,METAL);
            h.strut(-.202,.65,.32,-.08,.79,.364,.025,METAL);
            h.box(.207,.617,.189,.348,.737,.212,EDGE);
            h.decal(2,.213,.277,.677,.12,.095,5);
        }
        // Narrow cast side frames. Everything above the drum clears the moving radome.
        for(int s:new int[]{-1,1}){
            double a=.413*s,d=.604*s;
            h.prism(0,a,d,EDGE,.48,-.419, .48,.43, .64,.43, 1.044,.318, 1.456,.233,
                1.488,-.21, 1.29,-.34,.844,-.419);
            h.tube(0,1.3,0,s*.351,a,.148,.148,n,METAL);
            h.tube(0,1.3,0,d,s*.631,.157,.157,n,SHADE);
            h.tube(0,1.3,0,s*.631,s*.646,.141,.134,n,PAINT);
            h.box(s*.442,.622,.321,s*.565,1.017,.361,PAINT);
            h.box(s*.431,.557,-.441,s*.586,.837,-.415,SHADE);
            if(mid) {
                h.decal(0,.647*s,1.30,0,.161,s*.201,3);
                h.decal(0,s*.606,.964,-.005,.292,s*.49,1);
                h.decal(0,s*.606,.652,-.065,.246,s*.59,4);
                continue;
            }
            h.decal(0,.647*s,1.30,0,.161,s*.201,3);
            for(int k=0;k<8;k++){
                double t=k*Math.PI/4;
                h.tube(0,1.3+.115*Math.cos(t),.115*Math.sin(t),s*.646,s*.659,.011,.011,6,METAL);
            }
            h.box(d,.816,-.256,s*.628,1.112,.246,SHADE);
            h.decal(0,s*.629,.964,-.005,.292,s*.49,1);
            h.decal(0,s*.605,.652,-.065,.246,s*.59,4);
            h.decal(2,-.442,s*.51,.693,-.124,.213,5);
            h.decal(2,.362,s*.503,.916,.104,.183,5);
            h.box(s*.425,1.005,.242,s*.579,1.081,.39,METAL);
            h.box(s*.445,1.027,.39,s*.56,1.059,.42,ICE);
            for(double z:new double[]{-.186,.157}){
                h.box(s*.628,.91,z,s*.652,.999,z+.03,EDGE);
                h.box(s*.63,.941,z-.01,s*.657,.967,z+.04,METAL);
            }
            h.strut(s*.623,.535,.289,s*.623,1.02,.258,.015,PAINT);
            h.strut(s*.623,1.02,.258,s*.623,1.244,.182,.015,PAINT);
            for(int k=0;k<3;k++) {
                double x=s*(.392-k*.032);
                h.strut(x,.586,.313,x,.855,.361,.012,GUN);
                h.strut(x,.855,.361,s*.303,.96,.272,.012,GUN);
                h.strut(s*.303,.96,.272,s*.247,.949,.038,.012,GUN);
            }
        }
        // The trunnion, lower radar band, radome and side-mounted director pitch together.
        c.tube(0,0,0,-.351,.351,.182,.182,n,SEAL);
        c.prism(0,-.315,.315,EDGE, -.134,-.281, -.134,.192, -.079,.294, .212,.294,
            .239,.206, .239,-.249, .122,-.331);
        c.tube(1,0,-.008,.239,.28,.381,.381,n,METAL);
        c.tube(1,0,-.008,.28,.319,.392,.392,n,EDGE);
        c.dome(hi?36:16,hi?8:4);
        c.tube(1,0,-.008,1.137,1.152,.38,.38,n,PAINT);
        if(hi) {
            for(int i=0;i<16;i++){
                double t=i*Math.PI/8;
                double x=.377*Math.cos(t),z=-.008+.377*Math.sin(t);
                c.box(x-.011,1.121,z-.011,x+.011,1.167,z+.011,EDGE);
                c.tube(1,x,z,.319,.339,.012,.012,6,METAL);
            }
            c.box(-.142,.432,-.389,.142,.719,-.372,PAINT);
            c.decal(2,-.39,0,.575,-.258,.262,2);
            for(int s:new int[]{-1,1}){
                c.strut(.19*s,.32,-.332,.19*s,1.138,-.332,.008,EDGE);
                c.box(s*.305,.021,-.124,s*.33,.231,.159,SHADE);
            }
        }
        // Asymmetric electro-optical pod with a visor, dark glass, brackets and cable.
        c.box(.302,.581,.045,.442,1.082,.213,PAINT);
        c.box(.442,.618,.073,.481,1.034,.195,SHADE);
        c.box(.481,.701,.009,.593,.955,.234,EDGE);
        c.tube(0,.849,.129,.593,.624,.079,.079,12,METAL);
        c.tube(2,.534,.858,.234,.291,.083,.081,16,ICE);
        c.tube(2,.534,.858,.291,.301,.063,.063,16,SEAL);
        c.tube(2,.534,.858,.301,.306,.049,.049,16,0x19455b);
        c.box(.445,.937,.234,.622,.964,.324,PAINT);
        c.box(.469,.658,.179,.609,.747,.313,PAINT);
        c.box(.486,.675,.313,.593,.726,.322,GUN);
        if(hi){
            c.decal(2,.307,.534,.858,.067,.067,7);
            c.decal(2,.323,.543,.70,.072,.033,7);
            c.strut(.476,1.021,.11,.54,1.006,-.052,.013,METAL);
            c.strut(.54,1.006,-.052,.54,.875,-.083,.013,METAL);
            c.strut(.54,.875,-.083,.54,.776,.016,.013,METAL);
            for(double y:new double[]{.606,1.046}) c.box(.424,y,.036,.461,y+.022,.217,METAL);
        }
        // Tapered stabilizer with open X braces. The muzzle projects beyond its end bearing.
        c.tube(2,0,0,.294,.361,.189,.189,n,METAL);
        c.tube(2,0,0,.361,.406,.164,.155,n,GUN);
        c.ring(.392,.436,.212,.212,.099,12,EDGE);
        c.ring(.932,.999,.141,.134,.083,12,EDGE);
        c.ring(.999,1.02,.109,.104,.083,12,METAL);
        for(int i=0;i<4;i++){
            double a=i*Math.PI/2, x=Math.cos(a)-Math.sin(a),y=Math.sin(a)+Math.cos(a);
            c.strut(x*.128,y*.128,.43,x*.087,y*.087,.947,.018,PAINT);
            if(hi || mid) {
                c.strut(x*.119,y*.119,.431,-y*.088,x*.088,.94,.013,EDGE);
                c.strut(-y*.119,x*.119,.431,x*.088,y*.088,.94,.013,PAINT);
            }
        }
        if(hi){
            r.tube(2,0,0,.406,1.456,.023,.023,8,SEAL);
            for(int i=0;i<6;i++){
                double a=i*Math.PI/3,x=.047*Math.cos(a),y=.047*Math.sin(a);
                r.tube(2,x,y,.406,TIP-.062,.017,.017,10,i%2==0?SEAL:GUN);
                r.tube(2,x,y,TIP-.062,TIP,.021,.021,10,METAL);
                r.tube(2,x,y,TIP,TIP+.001,.013,.013,10,BORE);
            }
            r.tube(2,0,0,1.244,1.269,.071,.071,16,METAL);
        } else {
            r.tube(2,0,0,.406,TIP,.063,.063,8,GUN);
            r.tube(2,0,0,1.244,1.269,.071,.071,8,METAL);
        }
        r.tube(2,0,0,TIP-.123,TIP-.062,.079,.079,16,GUN);
        r.tube(2,0,0,TIP-.112,TIP-.097,.081,.081,16,METAL);
        return new Parts(b.bake(),h.bake(),c.bake(),r.bake());
    }

    private static final class Mesh {
        private List<Float> out=new ArrayList<>();
        private float[] data;
        Mesh bake(){
            data=new float[out.size()];
            for(int i=0;i<data.length;i++) data[i]=out.get(i);
            out=null;
            return this;
        }
        void draw(PoseStack pose,VertexConsumer vc,int light) {
            var m=pose.last().pose();
            var n=pose.last().normal();
            for(int i=0;i<data.length;i+=11) {
                float x=data[i],y=data[i+1],z=data[i+2],a=data[i+3],b=data[i+4],c=data[i+5];
                // Submit the complete vertex to the consumer (also supports shader wrappers).
                vc.vertex(m.m00()*x+m.m10()*y+m.m20()*z+m.m30(),
                          m.m01()*x+m.m11()*y+m.m21()*z+m.m31(),
                          m.m02()*x+m.m12()*y+m.m22()*z+m.m32(),
                          data[i+6],data[i+7],data[i+8],1F,data[i+9],data[i+10],
                          OverlayTexture.NO_OVERLAY,light,
                          n.m00()*a+n.m10()*b+n.m20()*c,
                          n.m01()*a+n.m11()*b+n.m21()*c,
                          n.m02()*a+n.m12()*b+n.m22()*c);
            }
        }
        void vertex(Vector3f p,Vector3f n,int color,int tile,int u,int v) {
            out.add(p.x);out.add(p.y);out.add(p.z);out.add(n.x);out.add(n.y);out.add(n.z);
            out.add(((color>>16)&255)/255F);out.add(((color>>8)&255)/255F);out.add((color&255)/255F);
            out.add((tile%4+.01f+.98f*u)/4);out.add((tile/4+.01f+.98f*v)/2);
        }
        void face(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int color,int tile) {
            Vector3f normal=new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
            vertex(a,normal,color,tile,0,1);vertex(b,normal,color,tile,1,1);
            vertex(c,normal,color,tile,1,0);vertex(d,normal,color,tile,0,0);
        }
        static Vector3f point(int axis,double u,double v,double w) {
            return switch(axis){
                case 0 -> new Vector3f((float)w,(float)u,(float)v);
                case 1 -> new Vector3f((float)v,(float)w,(float)u);
                default -> new Vector3f((float)u,(float)v,(float)w);
            };
        }
        void decal(int axis,double w,double u,double v,double width,double height,int tile) {
            double a=u-width/2,b=u+width/2,c=v-height/2,d=v+height/2;
            if(axis==0 || axis==1) {
                // UV horizontal runs along v, vertical along u.
                face(point(axis,a,d,w),point(axis,a,c,w),point(axis,b,c,w),point(axis,b,d,w),0xffffff,tile);
            } else face(point(axis,a,c,w),point(axis,b,c,w),point(axis,b,d,w),point(axis,a,d,w),0xffffff,tile);
        }
        void box(double x,double y,double z,double X,double Y,double Z,int color) {
            double a=Math.min(x,X),b=Math.max(x,X);
            prism(2,z,Z,color,a,y,b,y,b,Y,a,Y);
        }
        void prism(int axis,double lo,double hi,int color,double... xy) {
            int n=xy.length/2;
            double area=0;
            for(int i=0;i<n;i++){
                int j=(i+1)%n;
                area+=xy[2*i]*xy[2*j+1]-xy[2*i+1]*xy[2*j];
            }
            Vector3f[] a=new Vector3f[n],b=new Vector3f[n];
            for(int i=0;i<n;i++){
                int k=area<0?n-1-i:i;
                a[k]=point(axis,xy[2*i],xy[2*i+1],Math.min(lo,hi));
                b[k]=point(axis,xy[2*i],xy[2*i+1],Math.max(lo,hi));
            }
            for(int i=0;i<n;i++){
                int j=(i+1)%n;
                face(a[i],a[j],b[j],b[i],color,0);
            }
            for(int i=1;i<n-1;i+=2) {
                int j=Math.min(n-1,i+2);
                face(a[j],a[i+1],a[i],a[0],color,0);
                face(b[0],b[i],b[i+1],b[j],color,0);
            }
        }
        void tube(int axis,double u,double v,double start,double end,double r,double R,int n,int color){
            // Vertical tubes take (x,z), whereas cyclic coordinates on the Y axis are (z,x).
            if(axis==1) cylinder(1,v,u,start,end,r,R,0,n,color);
            else cylinder(axis,u,v,start,end,r,R,0,n,color);
        }
        void ring(double start,double end,double r,double R,double hole,int n,int color){
            cylinder(2,0,0,start,end,r,R,hole,n,color);
        }
        void cylinder(int axis,double u,double v,double start,double end,double r,double R,double hole,int n,int color){
            if(end<start){cylinder(axis,u,v,end,start,R,r,hole,n,color);return;}
            // Pair adjacent triangles of each solid end cap into a convex quad.
            // The former fan spent a full quad per segment with a degenerate triangle.
            if(hole==0) {
                for(int i=1;i<n-1;i+=2){
                    double a=i*2*Math.PI/n,b=(i+1)*2*Math.PI/n,c=Math.min(i+2,n-1)*2*Math.PI/n;
                    face(point(axis,u+r,v,start),point(axis,u+r*Math.cos(c),v+r*Math.sin(c),start),
                         point(axis,u+r*Math.cos(b),v+r*Math.sin(b),start),point(axis,u+r*Math.cos(a),v+r*Math.sin(a),start),color,0);
                    face(point(axis,u+R,v,end),point(axis,u+R*Math.cos(a),v+R*Math.sin(a),end),
                         point(axis,u+R*Math.cos(b),v+R*Math.sin(b),end),point(axis,u+R*Math.cos(c),v+R*Math.sin(c),end),color,0);
                }
            }
            for(int i=0;i<n;i++){
                double a=i*2*Math.PI/n,b=(i+1)*2*Math.PI/n;
                double x=Math.cos(a),y=Math.sin(a),X=Math.cos(b),Y=Math.sin(b);
                var p=point(axis,u+r*x,v+r*y,start); var q=point(axis,u+r*X,v+r*Y,start);
                var t=point(axis,u+R*x,v+R*y,end); var s=point(axis,u+R*X,v+R*Y,end);
                face(p,q,s,t,color,0);
                if(hole==0)continue;
                var e=point(axis,u+hole*x,v+hole*y,start); var f=point(axis,u+hole*X,v+hole*Y,start);
                var g=point(axis,u+hole*x,v+hole*y,end); var h=point(axis,u+hole*X,v+hole*Y,end);
                face(f,e,g,h,SEAL,0);
                face(q,p,e,f,color,0);face(t,s,h,g,color,0);
            }
        }
        // Continuous normals across longitude and latitude seams, no internal cap polygons.
        void dome(int sides,int bands) {
            for(int i=0;i<sides;i++) {
                double a=2*Math.PI*i/sides,b=2*Math.PI*(i+1)/sides;
                for(int k=-1;k<bands;k++) {
                    double bottom=k<0?0:k*Math.PI/(2*bands);
                    double top=(k+1)*Math.PI/(2*bands);
                    domePoint(a,bottom,k<0,0,1);
                    domePoint(a,top,false,0,0);
                    domePoint(b,top,false,1,0);
                    domePoint(b,bottom,k<0,1,1);
                }
            }
        }
        void domePoint(double theta,double lat,boolean foot,int u,int v) {
            double x=Math.cos(theta)*Math.cos(lat),z=Math.sin(theta)*Math.cos(lat);
            double h=Math.sin(lat);
            var p=point(2,.373*x,foot?.319:1.255+.326*h,-.008+.373*z);
            vertex(p,point(2,x,h*1.144,z).normalize(),0xfdfdf9,0,u,v);
        }
        void strut(double x,double y,double z,double X,double Y,double Z,double radius,int color) {
            var a=point(2,x,y,z);var b=point(2,X,Y,Z);
            var dir=new Vector3f(b).sub(a).normalize();
            var u=dir.cross(Math.abs(dir.x)<.9f?new Vector3f(1,0,0):new Vector3f(0,1,0),new Vector3f()).normalize().mul((float)radius);
            var v=dir.cross(u,new Vector3f());
            Vector3f[] d={new Vector3f(u).add(v),new Vector3f(v).sub(u),new Vector3f(u).add(v).negate(),new Vector3f(u).sub(v)};
            for(int i=0;i<4;i++) {
                var m=d[i];var n=d[(i+1)%4];
                face(new Vector3f(a).add(m),new Vector3f(a).add(n),new Vector3f(b).add(n),new Vector3f(b).add(m),color,0);
            }
        }
    }
}

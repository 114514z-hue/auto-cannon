package dev.lorenzoellis.phalanx.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import dev.lorenzoellis.phalanx.network.FireVisualPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Global client rings and two world-space batches. Slots are reused, including at high RPM. */
@Mod.EventBusSubscriber(modid = "phalanx", value = Dist.CLIENT)
public final class ClientEffects {
    private static final ResourceLocation ATLAS = new ResourceLocation("phalanx", "textures/entity/burst.png");
    private static final Pool tracers = new Pool(64), flashes = new Pool(96), smoke = new Pool(96),
            casings = new Pool(96), impacts = new Pool(64);
    private static final Pool sparks=new Pool(224), dust=new Pool(64);
    private static final double SPEED = 250.0 / 20.0; // blocks per tick
    private static ClientLevel level;

    public static void accept(FireVisualPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        updateLevel(mc.level);
        double now = level.getGameTime() + mc.getFrameTime();
        double x = packet.turret().getX() + (double)packet.sx();
        double y = packet.turret().getY() + (double)packet.sy();
        double z = packet.turret().getZ() + (double)packet.sz();
        double dx = packet.ex()-packet.sx(), dy = packet.ey()-packet.sy(), dz = packet.ez()-packet.sz();
        double length = Math.sqrt(dx*dx+dy*dy+dz*dz);
        if (!Double.isFinite(length) || length > 520 || !Double.isFinite(x+y+z)) return;
        // Visual barrel axis comes from the original muzzle offset; bullet hit direction may differ slightly.
        double ax = packet.sx()-.5, ay = packet.sy()-1.3, az = packet.sz()-.5;
        double axisLen = Math.sqrt(ax*ax+ay*ay+az*az);
        if (axisLen < .01) return;
        ax /= axisLen; ay /= axisLen; az /= axisLen;
        double sideLen = Math.sqrt(ax*ax+az*az);
        double sideX = sideLen > .001 ? az/sideLen : 1, sideZ = sideLen > .001 ? -ax/sideLen : 0;

        if (level.getBlockEntity(packet.turret()) instanceof dev.lorenzoellis.phalanx.block.PhalanxBlockEntity be) {
            be.holdPose((float)Math.toDegrees(Math.atan2(-ax,az)), (float)Math.toDegrees(Math.atan2(ay,sideLen)));
        }
        // Extend only the visible tube. Keep the original hit point, including close obstructions.
        double extension=PhalanxRenderer.TIP-axisLen;
        x+=ax*extension; y+=ay*extension; z+=az*extension;
        dx-=ax*extension; dy-=ay*extension; dz-=az*extension;
        length=Math.sqrt(dx*dx+dy*dy+dz*dz);
        boolean forward=dx*ax+dy*ay+dz*az>0;
        double flight=forward ? Math.max(1.15,length/SPEED) : 0;
        int seed = packet.sequence()*0x9e3779b9 ^ packet.turret().hashCode();
        float noise = unit(seed), roll = unit(seed ^ 0x7f4a7c15)*6.283185F;
        Vec3 camera=mc.gameRenderer.getMainCamera().getPosition();
        double range=PhalanxConfig.TRACER_DISTANCE.get(), limit=range*range;
        double originDist=camera.distanceToSqr(x,y,z);
        if (PhalanxConfig.TRACERS.get() && forward && length > .001) {
            tracers.resize(PhalanxConfig.TRACER_POOL_SIZE.get());
            Slot s = tracers.take(x,y,z,now, flight+.48);
            s.dx=dx/length; s.dy=dy/length; s.dz=dz/length; s.length=length; s.speed=length/flight;
            int every = PhalanxConfig.TRACER_BRIGHT_EVERY.get();
            s.bright = every > 0 && Math.floorMod(packet.sequence(), every) == 0;
        }
        if(originDist<=limit) {
            Slot f = flashes.take(x,y,z,now,1.65);
            f.dx=ax; f.dy=ay; f.dz=az; f.roll=roll; f.scale=.73F+noise*.58F;
            if (originDist<48*48 && (packet.flags() & FireVisualPacket.SMOKE) != 0 && PhalanxConfig.MUZZLE_SMOKE.get()) {
                Slot s = smoke.take(x,y,z,now,15+noise*6);
                double sign = noise < .5 ? -1 : 1;
                s.dx=sideX*sign*.035+ax*.010; s.dy=.025+ay*.009; s.dz=sideZ*sign*.035+az*.010;
                s.roll=roll; s.scale=.17F+noise*.08F;
            }
            if (originDist<32*32 && (packet.flags() & FireVisualPacket.CASING) != 0 && PhalanxConfig.SHELL_CASINGS.get()) {
                Slot s = casings.take(x-ax*1.20+sideX*.22,y-ay*1.20-.12,z-az*1.20+sideZ*.22,now,10+noise*3);
                s.dx=sideX*.12-ax*.04; s.dy=.10+noise*.035; s.dz=sideZ*.12-az*.04;
                s.roll=roll; s.scale=.032F;
            }
        }
        if ((packet.flags() & FireVisualPacket.IMPACT) != 0 && PhalanxConfig.IMPACT_EFFECTS.get()) {
            double px=x+dx,py=y+dy,pz=z+dz,t=now+flight;
            double dist=camera.distanceToSqr(px,py,pz);
            if(dist>limit) return;
            Slot s=impacts.take(px,py,pz,t,2.55);
            s.scale=.46F+noise*.21F; s.roll=roll;
            if(dist>48*48)return;
            if(dist<24*24 || (packet.sequence()&1)==0) {
                Slot cloud=dust.take(px,py,pz,t+.32,8+noise*4);
                cloud.dx=-ax*.024; cloud.dy=.042; cloud.dz=-az*.024; cloud.roll=roll;
                cloud.scale=.24F+noise*.14F;
            }
            if (dist<32*32) {
                for(int k=0;k<(dist<16*16?6:3);k++) {
                    int key=seed+k*317;
                    double angle=unit(key+17)*Math.PI*2, v=.09+unit(key+1)*.19;
                    Slot p=sparks.take(px,py,pz,t,3+unit(key+29)*4);
                    p.dx=Math.sin(angle)*v-ax*.09; p.dy=unit(key+7)*.34-.06-ay*.05;
                    p.dz=Math.cos(angle)*v-az*.09; p.scale=.014F+unit(key+3)*.016F;
                }
            }
        }
    }

    private static float unit(int value) {
        value ^= value >>> 16; value *= 0x7feb352d; value ^= value >>> 15;
        return (value & 0xffff)/65535F;
    }

    private static void updateLevel(ClientLevel current) {
        if (current == level) return;
        level = current;
        tracers.clear(); flashes.clear(); smoke.clear(); casings.clear(); impacts.clear(); sparks.clear(); dust.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        updateLevel(mc.level);
        if (level == null) return;
        double now = level.getGameTime() + event.getPartialTick();
        if (!tracers.active(now) && !flashes.active(now) && !smoke.active(now) && !casings.active(now) && !impacts.active(now) && !sparks.active(now) && !dust.active(now)) return;
        Vec3 eye = event.getCamera().getPosition();
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        Matrix4f matrix = event.getPoseStack().last().pose();
        double range = PhalanxConfig.TRACER_DISTANCE.get(), limit = range*range;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, ATLAS);
        RenderSystem.setShaderColor(1,1,1,1);
        try {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            if (tracers.active(now) && PhalanxConfig.TRACERS.get()) for (int i=0;i<tracers.limit;i++) {
                Slot s=tracers.slots[i]; double age=now-s.born;
                if (age < 0 || age >= s.life) continue;
                double head=Math.min(s.length,age*s.speed);
                double tail=Math.max(0,(age-.48)*s.speed);
                if (head-tail < .001) continue;
                float x=(float)(s.x+s.dx*head-eye.x), y=(float)(s.y+s.dy*head-eye.y), z=(float)(s.z+s.dz*head-eye.z);
                double ds=x*x+y*y+z*z;
                if (ds>limit) continue;
                float w=(s.bright?.064F:.037F)*(float)Math.max(1,Math.sqrt(ds)*.05);
                float a=(s.bright?1F:.6F)*(float)Math.min(1,(s.life-age)*2.1);
                double len=head-tail;
                if(ds<32*32) streak(buffer,matrix,left,x,y,z,s.dx*len,s.dy*len,s.dz*len,w*2.9F,1,.25F,.035F,a*.44F);
                streak(buffer,matrix,left,x,y,z,s.dx*len,s.dy*len,s.dz*len,w,1,.59F,.14F,a);
                streak(buffer,matrix,left,x,y,z,s.dx*len*.73,s.dy*len*.73,s.dz*len*.73,w*.44F,1,.97F,.74F,a);
                billboard(buffer,matrix,x,y,z,left,up,w*3,w*3,0,1,.65F,.22F,a,0);
            }
            float flashScale=PhalanxConfig.MUZZLE_FLASH_SCALE.get().floatValue();
            if (flashes.active(now)) for (int i=0;i<flashes.limit;i++) {
                Slot s=flashes.slots[i]; double age=now-s.born;
                if (age < 0 || age >= s.life) continue;
                float x=(float)(s.x-eye.x), y=(float)(s.y-eye.y), z=(float)(s.z-eye.z);
                float ds=x*x+y*y+z*z;
                if (ds > limit) continue;
                float alpha=(float)(1-age/s.life); alpha=Math.min(1,alpha*1.6F);
                float size=s.scale*flashScale*(.8F+.2F*alpha);
                double norm=Math.sqrt(s.dx*s.dx+s.dz*s.dz);
                double rx=norm>.001?s.dz/norm:1, rz=norm>.001?-s.dx/norm:0;
                double ux=s.dy*rz, uy=s.dz*rx-s.dx*rz, uz=-s.dy*rx;
                double c=Math.cos(s.roll), sn=Math.sin(s.roll);
                double a=rx*c+ux*sn, b=uy*sn, d=rz*c+uz*sn;
                double a2=-rx*sn+ux*c, b2=uy*c, d2=-rz*sn+uz*c;
                float fx=(float)(s.dx*.65*size), fy=(float)(s.dy*.65*size), fz=(float)(s.dz*.65*size);
                if(ds<24*24) billboard(buffer,matrix,x+fx*.43F,y+fy*.43F,z+fz*.43F,left,up,.49F*size,.49F*size,s.roll,1,.53F,.12F,alpha*.46F,0);
                quad(buffer,matrix,x+fx,y+fy,z+fz,fx,fy,fz,(float)(a*.46*size),(float)(b*.46*size),(float)(d*.46*size),1,1,1,alpha,4);
                quad(buffer,matrix,x+fx,y+fy,z+fz,fx,fy,fz,(float)(a2*.48*size),(float)(b2*.48*size),(float)(d2*.48*size),1,1,1,alpha,5);
                for(int j=0;j<(ds<16*16?4:2);j++){
                    float t=.15F+j*.235F, w=(.31F-j*.048F)*size;
                    billboard(buffer,matrix,x+fx*t,y+fy*t,z+fz*t,left,up,w,w,s.roll,1,1-.14F*j,.72F-.19F*j,alpha,7);
                }
            }
            if (impacts.active(now) && PhalanxConfig.IMPACT_EFFECTS.get()) for (int i=0;i<impacts.limit;i++) {
                Slot s=impacts.slots[i]; double age=now-s.born;
                if (age<0 || age>=s.life) continue;
                float x=(float)(s.x-eye.x), y=(float)(s.y-eye.y), z=(float)(s.z-eye.z);
                if (x*x+y*y+z*z>limit) continue;
                float progress=(float)(age/s.life), size=s.scale*(1+progress);
                float fade=1-progress;
                billboard(buffer,matrix,x,y,z,left,up,size,size,s.roll,1,.39F,.065F,fade,0);
                billboard(buffer,matrix,x,y,z,left,up,size*.54F,size*.54F,s.roll,1,.84F,.55F,fade*fade,7);
            }
            if (sparks.active(now)) for(int i=0;i<sparks.limit;i++){
                Slot s=sparks.slots[i]; double t=now-s.born;
                if(t<0||t>=s.life)continue;
                float x=(float)(s.x+s.dx*t-eye.x),y=(float)(s.y+s.dy*t-.023*t*t-eye.y),z=(float)(s.z+s.dz*t-eye.z);
                if(x*x+y*y+z*z>Math.min(limit,48*48))continue;
                float fade=(float)(1-t/s.life);
                double k=Math.min(t,1.1);
                streak(buffer,matrix,left,x,y,z,s.dx*k,(s.dy-.046*t+.023*k)*k,s.dz*k,s.scale,1,.31F+.56F*fade,.13F,fade);
            }
            finish(buffer);
            if(!smoke.active(now)&&!dust.active(now)&&!casings.active(now))return;

            RenderSystem.defaultBlendFunc();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            if (dust.active(now)) for(int i=0;i<dust.limit;i++){
                Slot s=dust.slots[i]; double t=now-s.born;
                if(t<0||t>=s.life) continue;
                float x=(float)(s.x+s.dx*t-eye.x),y=(float)(s.y+s.dy*t-eye.y),z=(float)(s.z+s.dz*t-eye.z);
                if(x*x+y*y+z*z>limit)continue;
                float p=(float)(t/s.life), w=s.scale+.61F*p;
                billboard(buffer,matrix,x,y,z,left,up,w,w,s.roll+p*.45F,.59F,.54F,.48F,.27F*(1-p),1);
            }
            if (smoke.active(now) && PhalanxConfig.MUZZLE_SMOKE.get()) for (int i=0;i<smoke.limit;i++) {
                Slot s=smoke.slots[i]; double age=now-s.born;
                if (age<0 || age>=s.life) continue;
                float x=(float)(s.x+s.dx*age-eye.x), y=(float)(s.y+s.dy*age-eye.y), z=(float)(s.z+s.dz*age-eye.z);
                if (x*x+y*y+z*z>limit) continue;
                float progress=(float)(age/s.life), size=s.scale+.26F*progress;
                billboard(buffer,matrix,x,y,z,left,up,size,size,s.roll+progress*.35F,.66F,.65F,.62F,(1-progress)*.25F,1);
            }
            if (casings.active(now) && PhalanxConfig.SHELL_CASINGS.get()) for (int i=0;i<casings.limit;i++) {
                Slot s=casings.slots[i]; double age=now-s.born;
                if (age<0 || age>=s.life) continue;
                float x=(float)(s.x+s.dx*age-eye.x), y=(float)(s.y+s.dy*age-.022*age*age-eye.y), z=(float)(s.z+s.dz*age-eye.z);
                if (x*x+y*y+z*z>Math.min(limit,32*32)) continue;
                float alpha=Math.min(1,(float)(s.life-age)*.4F);
                billboard(buffer,matrix,x,y,z,left,up,s.scale*.58F,s.scale*1.9F,s.roll+(float)age*.79F,1,1,1,alpha,2);
            }
            finish(buffer);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static void streak(BufferBuilder b,Matrix4f m,Vector3f left,float x,float y,float z,
                               double dx,double dy,double dz,float width,float r,float g,float blue,float alpha) {
        double vx=dy*z-dz*y,vy=dz*x-dx*z,vz=dx*y-dy*x;
        double length=Math.sqrt(vx*vx+vy*vy+vz*vz);
        if(length<.0001){vx=left.x;vy=left.y;vz=left.z;length=1;}
        float ax=(float)dx*.5F,ay=(float)dy*.5F,az=(float)dz*.5F;
        quad(b,m,x-ax,y-ay,z-az,ax,ay,az,(float)(vx*width/length),(float)(vy*width/length),(float)(vz*width/length),
             r,g,blue,alpha,3);
    }

    private static void finish(BufferBuilder buffer) {
        BufferBuilder.RenderedBuffer rendered=buffer.endOrDiscardIfEmpty();
        if (rendered!=null) BufferUploader.drawWithShader(rendered);
    }

    private static void billboard(BufferBuilder b,Matrix4f m,float x,float y,float z,Vector3f left,Vector3f up,
                                  float w,float h,float angle,float r,float g,float bl,float alpha,int tile) {
        float c=(float)Math.cos(angle), s=(float)Math.sin(angle);
        quad(b,m,x,y,z,(left.x*c+up.x*s)*w,(left.y*c+up.y*s)*w,(left.z*c+up.z*s)*w,
                (-left.x*s+up.x*c)*h,(-left.y*s+up.y*c)*h,(-left.z*s+up.z*c)*h,r,g,bl,alpha,tile);
    }

    private static void quad(BufferBuilder b,Matrix4f m,float x,float y,float z,float ax,float ay,float az,float bx,float by,float bz,
                             float r,float g,float bl,float alpha,int tile) {
        float u=(tile%4)*.25F+.002F, v=(tile/4)*.5F+.004F, endU=u+.246F,endV=v+.492F;
        b.vertex(m,x-ax-bx,y-ay-by,z-az-bz).uv(u,endV).color(r,g,bl,alpha).endVertex();
        b.vertex(m,x+ax-bx,y+ay-by,z+az-bz).uv(endU,endV).color(r,g,bl,alpha).endVertex();
        b.vertex(m,x+ax+bx,y+ay+by,z+az+bz).uv(endU,v).color(r,g,bl,alpha).endVertex();
        b.vertex(m,x-ax+bx,y-ay+by,z-az+bz).uv(u,v).color(r,g,bl,alpha).endVertex();
    }

    private static final class Slot {
        double x,y,z,dx,dy,dz,born=Double.NEGATIVE_INFINITY,life,length,speed;
        float scale,roll;
        boolean bright;
    }

    private static final class Pool {
        Slot[] slots;
        int cursor,limit;
        double latestEnd=Double.NEGATIVE_INFINITY;
        Pool(int capacity) { resize(capacity); }
        Slot take(double x,double y,double z,double now,double life) {
            Slot s=slots[cursor++]; if (cursor>=limit) cursor=0;
            s.x=x; s.y=y; s.z=z; s.born=now; s.life=life; latestEnd=Math.max(latestEnd,now+life);
            return s;
        }
        void resize(int size) {
            if (limit==size) return;
            slots=new Slot[size];
            for (int i=0;i<size;i++) slots[i]=new Slot();
            limit=size; cursor=0; latestEnd=Double.NEGATIVE_INFINITY;
        }
        boolean active(double now) { return latestEnd>now; }
        void clear() { for (Slot s:slots) s.born=Double.NEGATIVE_INFINITY; cursor=0; latestEnd=Double.NEGATIVE_INFINITY; }
    }
}

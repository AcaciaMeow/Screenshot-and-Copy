package sac;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.Window;
import sac.Settings.Size;
import sac.Windows.Bounds;
import static org.lwjgl.glfw.GLFW.*;
class Platform {
    static int limit(){return RenderSystem.getDevice().getMaxTextureSize();}
    static RenderTarget main(Minecraft mc){return mc.getMainRenderTarget();}
    static void refresh(Minecraft mc,Size s){
        main(mc).resize(s.width(),s.height());
        mc.gameRenderer.resize(s.width(),s.height());
    }
    static Bounds area(Window win){
        var monitors=glfwGetMonitors();
        if(monitors==null)throw new IllegalStateException(Lang.tr("window.monitor"));
        int[] x={0},y={0},w={0},h={0};
        Bounds best=null;long score=-1;
        for(int i=0;i<monitors.limit();i++){
            glfwGetMonitorWorkarea(monitors.get(i),x,y,w,h);
            int dx=Math.min(x[0]+w[0],win.getX()+win.getScreenWidth())-Math.max(x[0],win.getX());
            int dy=Math.min(y[0]+h[0],win.getY()+win.getScreenHeight())-Math.max(y[0],win.getY());
            long overlap=(long)Math.max(0,dx)*Math.max(0,dy);
            if(overlap>score){score=overlap;best=new Bounds(x[0],y[0],w[0],h[0]);}
        }
        return best;
    }
    static boolean full(Window w){return w.isFullscreen();}
    static boolean max(Window w){return glfwGetWindowAttrib(w.handle(),GLFW_MAXIMIZED)==GLFW_TRUE;}
    static void fullscreen(Window w){if(!full(w))w.toggleFullScreen();}
    static void maximize(Window w){glfwMaximizeWindow(w.handle());}
    static void restore(Window w){glfwRestoreWindow(w.handle());}
    static void move(Window w,int x,int y){glfwSetWindowPos(w.handle(),x,y);}
}

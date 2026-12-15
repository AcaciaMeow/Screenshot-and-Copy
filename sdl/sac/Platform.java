package sac;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.Window;
import sac.Settings.Size;
import sac.Windows.Bounds;
import static org.lwjgl.sdl.SDLVideo.*;
import org.lwjgl.sdl.SDL_Rect;
class Platform {
    static int limit(){return RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize();}
    static RenderTarget main(Minecraft mc){return mc.gameRenderer.mainRenderTarget();}
    static void refresh(Minecraft mc,Size s){} // Frame extraction resizes the target.
    static Bounds area(Window w){
        try(var rect=SDL_Rect.calloc()){
            if(!SDL_GetDisplayUsableBounds(SDL_GetDisplayForWindow(w.handle()),rect))
                throw new IllegalStateException(Lang.tr("window.monitor"));
            return new Bounds(rect.x(),rect.y(),rect.w(),rect.h());
        }
    }
    static boolean full(Window w){return (SDL_GetWindowFlags(w.handle())&SDL_WINDOW_FULLSCREEN)!=0;}
    static boolean max(Window w){return (SDL_GetWindowFlags(w.handle())&SDL_WINDOW_MAXIMIZED)!=0;}
    static void fullscreen(Window w){w.setFullscreen(true);}
    static void maximize(Window w){SDL_MaximizeWindow(w.handle());}
    static void restore(Window w){SDL_RestoreWindow(w.handle());}
    static void move(Window w,int x,int y){SDL_SetWindowPosition(w.handle(),x,y);}
}

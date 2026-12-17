// SPDX-License-Identifier: MPL-2.0

package sac;

import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

public class Ports {
    // A chat screen with a native history sink. No world, network or public clipboard.
    public static final class Game {
        public Game gui = this, input = this;
        String line;
        List<String> history = new ArrayList<>();

        public Game chat() {
            return this;
        }

        public String value() {
            return line;
        }

        public void remember(String text) {
            history.add(text);
        }

        public void setScreen(Object screen) {
            assert screen == null;
        }
    }

    static void checkChat() {
        Game g = new Game();
        Client.mc = g;
        g.line = "/say hello";
        assert !Client.key(g, 257) && g.history.isEmpty();
        g.line = "/sac notification off";
        assert !Client.key(g, 258) && g.history.isEmpty();
        assert Client.key(g, 257);
        g.line = "/screenshot-and-copy copy off";
        assert Client.key(g, 335);
        assert Client.submit("/sac help", false);
        assert Client.pending.isEmpty();
        assert g.history.equals(
                Arrays.asList("/sac notification off", "/screenshot-and-copy copy off"));
        assert Client.submit("/sac notification on", true);
        assert g.history.size() == 3;
        Client.pending.clear();
        Client.mc = null;
    }

    static void checkLanguage() {
        Lang.translator = Lang.bundled("zh_cn");
        assert Help.all().contains("截图与复制");
        assert Client.command("/sac format png");
        assert Client.pending.remove().contains("原版 PNG 保持原样");
        assert Client.command("/sac quality low");
        assert Client.pending.remove().contains("仍为无损 PNG") && Client.config.format.equals("png");
        assert Client.command("/sac format jpg");
        String msg = Client.pending.remove();
        assert msg.contains("low (0.50)") && msg.contains("自动复制已关闭");
        assert Client.command("/sac copy on");
        assert Client.pending.remove().contains("自动复制保存的 JPG");
        assert Client.command("/sac reset");
        assert Client.pending.remove().contains("high (0.92)")
                && Client.config.quality.equals("high");
        assert Client.command("/sac resolution 1080P");
        assert Client.pending.remove().contains("截图将按 1920×1080");
        Lang.translator = Lang.bundled("en_us");
        assert Help.all().contains("Screenshot and Copy");
        assert !Help.all().contains("截图");
        assert Client.command("/sac resolution 1080P");
        assert Client.pending.remove().contains("Screenshots will render at 1920×1080");
        assert Client.command("/sac resolution 0 1080");
        assert Client.pending.remove().contains("Dimensions must be positive");
        Lang.translator =
                (key, args) -> key.equals("sac.command.enable") ? "Custom translation" : key;
        assert Client.command("/sac enable");
        assert Client.pending.remove().contains("Custom translation");
        assert Lang.tr("config.link").startsWith("Open config");
        Lang.translator = null;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("sac-legacy-check");
        Path path = dir.resolve("screenshot-and-copy.json");
        try {
            Client.file = path;
            checkChat();
            checkLanguage();
            assert Client.command("/sac quality 0.907");
            assert "jpg".equals(Client.config.format)
                    && "0.907".equals(Settings.read(path).quality);
            assert Client.command("/sac quality ultra");
            assert "0.907".equals(Settings.read(path).quality);
            assert Client.command("/sac quality lossless");
            assert "png".equals(Client.config.format) && "0.907".equals(Client.config.quality);
            Settings config = Settings.read(path);
            config.presets.put("超宽", new Settings.Size(3440, 1440));
            config.write(path);
            assert !Client.command("/say normal");
            assert Client.command("/screenshot-and-copy resolution 超宽");
            assert Client.config.resolution.width == 3440;
            assert Client.complete("/sac resolution 超").equals(Collections.singletonList("超宽"));
            assert Client.complete("/sac window 超").equals(Collections.singletonList("超宽"));
            for (String factor : Settings.FACTORS) {
                assert Client.command("/sac factor " + factor);
                assert Client.config.factor.equals(factor);
            }
            Client.pending.clear();
            Client.command("/sac notification off");
            Client.command("/sac copy off");
            assert Client.pending.isEmpty() && !Client.config.copy;
            Client.command("/sac reset");
            assert Client.config.copy
                    && Client.config.notification
                    && Client.config.presets.containsKey("超宽");
            assert Client.config.factor.equals("2");
            BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
            Clipboard clipboard = new Clipboard("private SAC test");
            clipboard.setContents(new ClipboardImage(image), null);
            assert clipboard.getData(DataFlavor.imageFlavor) == image;
            System.out.println("OK");
        } finally {
            Files.deleteIfExists(path);
            Files.delete(dir);
        }
    }
}

// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.brigadier.CommandDispatcher;

import sac.Settings.Size;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

import javax.imageio.ImageIO;

public class Check {
    static void rejected(Runnable r) {
        try {
            r.run();
            throw new AssertionError("expected rejection");
        } catch (IllegalArgumentException expected) {
        }
    }

    public static void main(String[] args) throws Exception {
        Quality.main(args);
        Path dir = Files.createTempDirectory("sac-test");
        try {
            Client.init(dir, null);
            Lang.translator = Lang.bundled("zh_cn");
            List<String> messages = new ArrayList<>();
            Client.output = (msg, link) -> messages.add(msg + (link ? "#link" : ""));
            var d = new CommandDispatcher<Object>();
            Client.register(d);
            var src = new Object();
            var f = Client.file;
            var s = Settings.read(f);
            for (String root : List.of("sac", "screenshot-and-copy")) {
                var choices = d.getCompletionSuggestions(d.parse(root + " ", src)).get().getList();
                assert choices.stream().noneMatch(x -> x.getText().equals("status"));
                assert d.getRoot().getChild(root).getChild("status") == null;
                assert d.execute(root, src) == 1;
                assert messages.getLast().contains("自动复制 开") && messages.getLast().contains("倍率 2");
                assert d.execute(root + " help", src) == 1;
                String help = messages.getLast();
                for (var topic : Help.topics.values()) {
                    assert choices.stream().anyMatch(x -> x.getText().equals(topic.name()));
                    assert help.contains(topic.usage());
                    assert d.execute(root + " help " + topic.name(), src) == 1;
                    assert messages.getLast().contains(topic.usage());
                }
                var argsHelp =
                        d.getCompletionSuggestions(d.parse(root + " help co", src)).get().getList();
                assert argsHelp.stream().anyMatch(x -> x.getText().equals("copy"));
                String original = Files.readString(f);
                for (String invalid :
                        List.of(
                                "copy",
                                "copy abc",
                                "copy off on",
                                "delay",
                                "delay xxx",
                                "delay 0",
                                "delay 61",
                                "resolution 100",
                                "resolution x 100",
                                "resolution 90000 1",
                                "window 12 x",
                                "format jpeg",
                                "quality 99",
                                "quality ultra",
                                "quality NaN",
                                "quality 1.000001",
                                "quality -0.1",
                                "quality 0.5 0.7",
                                "factor 5",
                                "notification true",
                                "reset now",
                                "enable no",
                                "disable now",
                                "help wrong")) {
                    assert d.execute(root + " " + invalid, src) == 0 : invalid;
                    assert messages.getLast()
                                    .contains(Help.topics.get(invalid.split(" ")[0]).usage())
                            : invalid;
                    assert Files.readString(f).equals(original);
                }
                for (String typo : List.of("cop", "cpoy off", "coy", "coppy", "copx")) {
                    assert d.execute(root + " " + typo, src) == 0;
                    assert messages.getLast().contains("Ctrl+V") : typo;
                    assert Files.readString(f).equals(original);
                }
                assert d.execute(root + " status", src) == 0;
                assert messages.getLast().contains("/sac help");
                assert d.execute(root + "  copy   off", src) == 1;
                assert !Client.config.copy;
                assert d.execute(root + " copy on", src) == 1;
                assert Client.config.copy;
            }
            Lang.translator = Lang.bundled("en_us");
            assert d.execute("sac", src) == 1;
            assert messages.getLast().contains("Auto-copy On");
            assert d.execute("sac help", src) == 1;
            assert messages.getLast().contains("Screenshot and Copy")
                    && !messages.getLast().contains("截图");
            assert d.execute("sac help window", src) == 1;
            assert messages.getLast().contains("width height");
            assert d.execute("sac resolution 0 0", src) == 0;
            assert messages.getLast().contains("Dimensions must be positive");
            assert d.execute("sac window 123", src) == 0;
            assert messages.getLast().contains("Choose a preset");
            var qualities =
                    d.getCompletionSuggestions(d.parse("sac quality ", src)).get().getList();
            assert qualities.stream()
                    .map(x -> x.getText())
                    .toList()
                    .equals(List.of("high", "lossless", "low", "standard"));
            assert d.execute("sac help quality", src) == 1;
            assert messages.getLast().contains("4:4:4") && messages.getLast().contains("0.90");
            assert Client.config.quality.equals("high") && Client.config.format.equals("default");
            assert d.execute("sac format jpg", src) == 1;
            assert messages.getLast().contains("high (0.92)")
                    && messages.getLast().contains("saved JPG");
            for (String quality : List.of("high", "standard", "low", "0.875", ".9", "1.0")) {
                assert d.execute("sac quality " + quality, src) == 1;
                assert Client.config.format.equals("jpg");
                assert Client.config.quality.equals(quality)
                        && Settings.read(f).quality.equals(quality);
                assert messages.getLast().contains(quality);
            }
            assert d.execute("sac quality lossless", src) == 1;
            assert messages.getLast().contains("lossless PNG")
                    && messages.getLast().contains("saved PNG");
            assert Client.config.format.equals("png") && Client.config.quality.equals("1.0");
            assert d.execute("sac quality standard", src) == 1;
            assert messages.getLast().contains("PNG remains lossless")
                    && messages.getLast().contains("/sac format jpg");
            assert Client.config.format.equals("png")
                    && Settings.read(f).quality.equals("standard");
            assert d.execute("sac format jpg", src) == 1;
            assert Client.config.quality.equals("standard");
            assert d.execute("sac format png", src) == 1;
            assert d.execute("sac quality 0.912", src) == 1;
            assert Settings.read(f).format.equals("png")
                    && Settings.read(f).quality.equals("0.912");
            assert d.execute("sac", src) == 1;
            assert messages.getLast().contains("Lossless PNG")
                    && messages.getLast().contains("0.912 (inactive)");
            assert d.execute("sac copy off", src) == 1;
            assert d.execute("sac format jpg", src) == 1;
            assert messages.getLast().contains("0.912")
                    && messages.getLast().contains("Auto-copy is off");
            assert d.execute("sac reset", src) == 1;
            assert Client.config.format.equals("default") && Client.config.quality.equals("high");
            assert d.execute("sac quality low", src) == 1;
            assert Client.config.format.equals("jpg") && Client.config.quality.equals("low");
            assert d.execute("sac reset", src) == 1;
            messages.clear();
            assert s.options("resolution")
                    .equals(List.of("default", "720P", "1080P", "2K", "4K", "8K"));
            assert s.parse("4k").scale("2", messages::add).equals(s.parse("8K"));
            assert s.parse("8K").scale("2", messages::add).equals(new Size(15360, 8640));
            rejected(() -> s.parse("8K").scale("3", messages::add));
            rejected(() -> new Size(15361, 1));
            rejected(() -> new Size(8641, 8641));
            rejected(() -> new Size(0, 1));
            assert new Size(8640, 15360).scale("1", messages::add).equals(new Size(8640, 15360));
            assert messages.isEmpty();
            assert new Size(1921, 1082).scale("1/3", messages::add).equals(new Size(640, 360));
            assert messages.size() == 1;
            assert Windows.units(1920, 1920, 3840) == 960;
            s.presets.put("超宽", new Size(3440, 1440));
            s.write(f);
            for (String name : List.of("resolution", "window")) {
                var suggestions =
                        d.getCompletionSuggestions(d.parse("sac " + name + " ", src)).get();
                assert suggestions.getList().stream().anyMatch(x -> x.getText().equals("超宽"));
            }
            assert d.execute("screenshot-and-copy resolution 超宽", src) == 1;
            assert messages.getLast().endsWith("#link");
            assert Client.config.resolution.width() == 3440;
            for (String factor : Settings.FACTORS) {
                assert d.execute("sac factor " + factor, src) == 1;
                assert Settings.read(f).factor.equals(factor);
            }
            assert d.execute("sac factor 5", src) == 0;
            int count = messages.size();
            d.execute("sac notification off", src);
            d.execute("sac copy off", src);
            d.execute("sac", src);
            d.execute("sac help", src);
            assert messages.size() == count && Client.muted() && !Client.config.copy;
            d.execute("sac notification on", src);
            assert messages.size() == count + 1;
            d.execute("sac disable", src);
            assert !Client.config.enabled;
            d.execute("sac enable", src);
            assert Client.config.enabled;
            d.execute("sac reset", src);
            assert Settings.read(f).parse("超宽").width() == 3440;
            assert Client.config.factor.equals("2") && Client.config.copy;
            var img = new BufferedImage(63, 27, BufferedImage.TYPE_INT_ARGB);
            var png = dir.resolve("sample.png");
            ImageIO.write(img, "png", png.toFile());
            byte[] bytes = Files.readAllBytes(png);
            s.format = "jpg";
            s.quality = "standard";
            Path jpg = Images.export(img, png, s);
            assert ImageIO.read(jpg.toFile()).getWidth() == 63;
            assert !Images.export(img, png, s).equals(jpg);
            assert Arrays.equals(bytes, Files.readAllBytes(png));
            Files.writeString(f, "{bad");
            assert d.execute("sac reset", src) == 0;
            assert Files.readString(f).equals("{bad");
        } finally {
            try (var paths = Files.list(dir)) {
                for (var p : paths.toList()) Files.delete(p);
            }
            Files.delete(dir);
        }
    }
}

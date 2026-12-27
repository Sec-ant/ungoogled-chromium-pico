import com.android.aapt.Resources.XmlElement;
import com.android.aapt.Resources.XmlNode;
import com.android.tools.r8.CompilationMode;
import com.android.tools.r8.D8;
import com.android.tools.r8.D8Command;
import com.android.tools.r8.OutputMode;
import com.android.tools.r8.origin.PathOrigin;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.*;

public final class PicoBundle {
    private static final String UPSTREAM = "org.ungoogled.chromium.stable";
    private static final String PACKAGE = "org.ungoogled.chromium.picoxr";

    // AAPT2's compiled references contain length-prefixed UTF-8 strings. Keep
    // their byte lengths unchanged, including shortcuts and search authorities.
    private static byte[] rename(byte[] bytes) {
        var encoding = StandardCharsets.ISO_8859_1;
        byte[] result = new String(bytes, encoding)
                .replace(UPSTREAM, PACKAGE)
                .replace("Ungoogled Chromium", "Ungoogled for PICO").getBytes(encoding);
        if (result.length != bytes.length) throw new IllegalStateException("Variable-size resource edit");
        return result;
    }

    private static String androidName(XmlElement e) {
        return e.getAttributeList().stream().filter(a -> a.getName().equals("name"))
                .findFirst().orElseThrow().getValue();
    }

    private static XmlElement.Builder child(XmlElement.Builder parent, String tag) {
        return parent.getChildBuilderList().stream().filter(XmlNode.Builder::hasElement)
                .map(XmlNode.Builder::getElementBuilder)
                .filter(e -> e.getName().equals(tag)).findFirst().orElseThrow();
    }

    private static byte[] mergeManifest(byte[] original, XmlElement overlay, boolean base, boolean chrome)
            throws IOException {
        var doc = XmlNode.parseFrom(original).toBuilder();
        var root = doc.getElementBuilder();
        var app = child(root, "application");
        for (var top : overlay.getChildList()) {
            var element = top.getElement();
            switch (element.getName()) {
                case "queries" -> {
                    if (base) child(root, "queries").addAllChild(element.getChildList());
                }
                case "uses-permission" -> {
                    if (base) root.addChild(0, top);
                }
                case "application" -> {
                    for (var item : element.getChildList()) {
                        if (!item.hasElement()) continue;
                        var addition = item.getElement();
                        if (addition.getName().equals("uses-native-library") || addition.getName().equals("meta-data")) {
                            if (base) app.addChild(item);
                        } else if (chrome && androidName(addition).startsWith(PACKAGE + ".")) {
                            app.addChild(item);
                        } else if (chrome) {
                            var existing = app.getChildBuilderList().stream()
                                    .filter(XmlNode.Builder::hasElement)
                                    .map(XmlNode.Builder::getElementBuilder)
                                    .filter(e -> e.getName().equals("activity"))
                                    .filter(e -> androidName(e.build()).equals(androidName(addition)))
                                    .findFirst().orElseThrow();
                            for (var attr : addition.getAttributeList()) {
                                if (!attr.getName().equals("name")) existing.addAttribute(attr);
                            }
                            existing.addAllChild(addition.getChildList());
                        }
                    }
                }
            }
        }
        // PICO checks the app tag while probing XR from a regular tab. Keep
        // every window except the session host on the 2D compositor.
        var handoff = child(overlay.toBuilder(), "application").getChildList().stream()
                .filter(n -> n.hasElement() && n.getElement().getName().equals("activity"))
                .filter(n -> androidName(n.getElement()).equals(PACKAGE + ".OpenInPico"))
                .findFirst().orElseThrow();
        var flat = handoff.getElement().getChildList().stream()
                .filter(n -> n.getElement().getName().equals("meta-data")).findFirst().orElseThrow();
        for (var node : app.getChildBuilderList()) {
            if (!node.hasElement()) continue;
            var activity = node.getElementBuilder();
            if (!activity.getName().equals("activity")) continue;
            if (activity.getChildList().stream().noneMatch(n ->
                    n.getElement().getName().equals("meta-data")
                    && androidName(n.getElement()).equals("pvr.app.type"))) {
                activity.addChild(flat);
            }
        }
        return doc.build().toByteArray();
    }

    // Keep the upstream native ABI and all other Chrome classes. Limit the
    // overlay to the named JNI probe, and fail on any accidental collision.
    private static void mergeDex(Path chrome, Path pico, Path work) throws Exception {
        var source = new PathOrigin(pico);
        var output = Files.createDirectory(work.resolve("merged"));
        var builder = D8Command.builder().setMinApiLevel(29).setMode(CompilationMode.RELEASE)
                .addDexProgramData(Files.readAllBytes(chrome), new PathOrigin(chrome))
                .addDexProgramData(Files.readAllBytes(pico), source)
                .setOutput(output, OutputMode.DexIndexed);
        var replacements = new java.util.HashSet<String>();
        builder.setClassConflictResolver((type, origins, diagnostics) -> {
            if (!type.getDescriptor().equals("Lorg/chromium/device/vr/XrFeatureStatus;")
                    || !origins.contains(source)) throw new IllegalStateException("Duplicate " + type);
            replacements.add(type.getDescriptor());
            return source;
        });
        D8.run(builder.build());
        if (replacements.size() != 1 || Files.exists(output.resolve("classes2.dex"))) {
            throw new IllegalStateException("Unexpected Chromium DEX layout");
        }
    }

    public static void main(String[] args) throws Exception {
        var work = Path.of(args[1]);
        var overlay = XmlNode.parseFrom(Files.readAllBytes(work.resolve("overlay.xml"))).getElement();
        try (var bundle = new ZipFile(args[0]);
             var output = new ZipOutputStream(new BufferedOutputStream(
                     Files.newOutputStream(work.resolve("Pico.aab"))))) {
            var chromeDex = "chrome/dex/classes.dex";
            var chrome = work.resolve("chrome.dex");
            Files.copy(bundle.getInputStream(bundle.getEntry(chromeDex)), chrome);
            mergeDex(chrome, work.resolve("classes.dex"), work);
            output.setLevel(1);
            for (var entries = bundle.entries(); entries.hasMoreElements();) {
                var entry = entries.nextElement();
                var name = entry.getName();
                if (name.startsWith("META-INF/")) continue;
                var target = new ZipEntry(name);
                target.setTime(entry.getTime());
                output.putNextEntry(target);
                try (var input = bundle.getInputStream(entry)) {
                    if (name.equals(chromeDex)) {
                        Files.copy(work.resolve("merged/classes.dex"), output);
                    } else if (name.endsWith("/resources.pb") || name.endsWith(".xml") &&
                            (name.contains("/manifest/") || name.contains("/res/"))) {
                        var data = rename(input.readAllBytes());
                        if (name.equals("base/manifest/AndroidManifest.xml")
                                || name.equals("chrome/manifest/AndroidManifest.xml")
                                || name.equals("xr/manifest/AndroidManifest.xml")) {
                            data = mergeManifest(data, overlay, name.startsWith("base/"), name.startsWith("chrome/"));
                        }
                        output.write(data);
                    } else {
                        input.transferTo(output);
                    }
                }
                output.closeEntry();
            }
        }
    }
}

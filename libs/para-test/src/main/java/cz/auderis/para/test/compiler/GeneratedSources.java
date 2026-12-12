package cz.auderis.para.test.compiler;

import org.jspecify.annotations.Nullable;

import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Tracks compiler source outputs, independently of other files in the workspace. */
final class GeneratedSources extends ForwardingJavaFileManager<StandardJavaFileManager> {

    private final Map<String, JavaFileObject> sources = new LinkedHashMap<>();

    GeneratedSources(StandardJavaFileManager files) {
        super(files);
    }

    @Override
    public JavaFileObject getJavaFileForOutput(Location location, String name, JavaFileObject.Kind kind,
                                              @Nullable FileObject sibling) throws IOException {
        final JavaFileObject output = super.getJavaFileForOutput(location, name, kind, sibling);
        if (kind == JavaFileObject.Kind.SOURCE) {
            sources.put(name.replace('.', '/') + kind.extension, output);
        }
        return output;
    }

    Map<String, String> snapshot() throws IOException {
        final var copy = new LinkedHashMap<String, String>();
        for (final Map.Entry<String, JavaFileObject> entry : sources.entrySet()) {
            final String content = entry.getValue().getCharContent(false).toString();
            copy.put(entry.getKey(), content);
        }
        return copy;
    }
}

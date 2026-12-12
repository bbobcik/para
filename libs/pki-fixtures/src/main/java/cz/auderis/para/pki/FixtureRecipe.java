package cz.auderis.para.pki;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

record FixtureRecipe(String seed, List<String> identities) {

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9-]{0,61}[a-z0-9]|[a-z]");

    FixtureRecipe {
        identities = List.copyOf(identities);
    }

    static FixtureRecipe read(Path file) throws IOException {
        final var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(0);
        options.setCodePointLimit(65536);
        final var constructor = new SafeConstructor(options);
        final var yaml = new Yaml(constructor);
        final Object parsed;
        try (Reader reader = Files.newBufferedReader(file)) {
            parsed = yaml.load(reader);
        }
        if (!(parsed instanceof java.util.Map<?, ?> map)
                || !map.keySet().equals(Set.of("seed", "identities"))
                || !(map.get("seed") instanceof String seed) || seed.isBlank()
                || !(map.get("identities") instanceof List<?> entries) || entries.isEmpty()) {
            throw new IllegalArgumentException("Expected a nonblank fixture seed and a nonempty identities list");
        }
        final var names = new ArrayList<String>();
        for (final Object entry : entries) {
            if (!(entry instanceof String name) || !NAME.matcher(name).matches()
                    || Set.of("trust", "root", "intermediate").contains(name) || names.contains(name)) {
                throw new IllegalArgumentException("Expected unique lowercase DNS labels excluding root, intermediate and trust");
            }
            names.add(name);
        }
        return new FixtureRecipe(seed, names);
    }
}

package cz.auderis.para.pki;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

record FixtureRecipe(String seed, FixtureAlgorithm algorithm, List<FixtureProfile> identities, Set<String> formats) {

    FixtureRecipe {
        formats = Set.copyOf(formats);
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
                || !Set.of("seed", "identities", "algorithm", "formats", "rsaBits", "rsaDigest").containsAll(map.keySet())
                || !(map.get("seed") instanceof String seed) || seed.isBlank()
                || !(map.get("identities") instanceof List<?> entries) || entries.isEmpty()) {
            throw new IllegalArgumentException("Expected a nonblank fixture seed and a nonempty identities list");
        }
        final boolean explicit = map.containsKey("algorithm");
        final Object selection = explicit ? map.get("algorithm") : "Ed25519";
        if (!(selection instanceof String valueName)) {
            throw new IllegalArgumentException("Expected a fixture algorithm");
        }
        final FixtureAlgorithm algorithm = FixtureAlgorithm.parse(valueName, map);
        final var names = new HashSet<String>();
        final var profiles = new ArrayList<FixtureProfile>();
        for (final Object entry : entries) {
            final FixtureProfile profile = FixtureProfile.parse(entry, explicit, algorithm);
            if (!names.add(profile.name())) {
                throw new IllegalArgumentException("Expected unique identity names");
            }
            profiles.add(profile);
        }
        final var formats = new HashSet<String>();
        if (map.containsKey("formats")) {
            if (!(map.get("formats") instanceof List<?> values)) {
                throw new IllegalArgumentException("Expected a list of additional fixture formats");
            }
            for (final Object value : values) {
                if (!(value instanceof String format) || !Set.of("PEM", "BASE64", "JKS").contains(format)
                        || !formats.add(format)) {
                    throw new IllegalArgumentException("Expected distinct PEM, BASE64 or JKS formats");
                }
            }
        }
        return new FixtureRecipe(seed, algorithm, profiles, formats);
    }
}

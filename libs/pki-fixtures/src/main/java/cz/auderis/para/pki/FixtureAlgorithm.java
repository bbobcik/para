package cz.auderis.para.pki;

import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.util.PrivateKeyInfoFactory;
import org.bouncycastle.crypto.util.SubjectPublicKeyInfoFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Map;

sealed interface FixtureAlgorithm {

    String signature();

    static FixtureAlgorithm parse(String value, Map<?, ?> recipe) {
        if ("Ed25519".equals(value)) {
            if (recipe.containsKey("rsaBits") || recipe.containsKey("rsaDigest")) {
                throw new IllegalArgumentException("rsaBits and rsaDigest require algorithm RSA");
            }
            return new Ed25519();
        }
        if (!"RSA".equals(value)) {
            throw new IllegalArgumentException("Expected RSA or Ed25519 fixture algorithm");
        }
        final Object digest = recipe.containsKey("rsaDigest") ? recipe.get("rsaDigest") : "SHA-256";
        if (!(digest instanceof String name)) {
            throw new IllegalArgumentException("Expected a string for rsaDigest");
        }
        final String signature = switch (name) {
            case "SHA-256" -> "SHA256withRSA";
            case "SHA-384" -> "SHA384withRSA";
            case "SHA-512" -> "SHA512withRSA";
            default -> throw new IllegalArgumentException("Expected SHA-256, SHA-384 or SHA-512 for rsaDigest");
        };
        final var defaults = new Rsa(3072, signature);
        return defaults.withSize(recipe);
    }

    default FixtureAlgorithm withSize(Map<?, ?> settings) {
        if (!settings.containsKey("rsaBits")) {
            return this;
        }
        if (!(this instanceof Rsa rsa) || !(settings.get("rsaBits") instanceof Integer bits)
                || bits < 2048 || bits > 8192 || bits % 8 != 0) {
            throw new IllegalArgumentException("Expected RSA with byte-aligned rsaBits from 2048 to 8192");
        }
        return new Rsa(bits, rsa.signature());
    }

    // Public, intentionally predictable test keys. No production key inputs.
    default KeyPair key(String seed, String name) throws GeneralSecurityException, IOException {
        final MessageDigest hash = MessageDigest.getInstance("SHA-256");
        final byte[] material = (seed + "\0" + name).getBytes(StandardCharsets.UTF_8);
        final byte[] digest = hash.digest(material);
        return switch (this) {
            case Rsa rsa -> rsa(digest, rsa.bits());
            case Ed25519 ignored -> ed25519(digest);
        };
    }

    record Rsa(int bits, String signature) implements FixtureAlgorithm {
    }

    record Ed25519() implements FixtureAlgorithm {
        @Override
        public String signature() {
            return "Ed25519";
        }
    }

    private static KeyPair rsa(byte[] digest, int bits) throws GeneralSecurityException {
        // Reproducible only for a fixed JDK/provider. All fixture inputs are public.
        final SecureRandom random = SecureRandom.getInstance("SHA1PRNG");
        random.setSeed(digest);
        final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits, random);
        return generator.generateKeyPair();
    }

    private static KeyPair ed25519(byte[] digest) throws GeneralSecurityException, IOException {
        final var secret = new Ed25519PrivateKeyParameters(digest, 0);
        final KeyFactory factory = KeyFactory.getInstance("Ed25519");
        final byte[] pkcs8 = PrivateKeyInfoFactory.createPrivateKeyInfo(secret).getEncoded();
        final byte[] x509 = SubjectPublicKeyInfoFactory.createSubjectPublicKeyInfo(secret.generatePublicKey()).getEncoded();
        final var privateSpec = new PKCS8EncodedKeySpec(pkcs8);
        final var publicSpec = new X509EncodedKeySpec(x509);
        return new KeyPair(factory.generatePublic(publicSpec), factory.generatePrivate(privateSpec));
    }
}

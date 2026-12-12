package cz.auderis.para.pki;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.util.PrivateKeyInfoFactory;
import org.bouncycastle.crypto.util.SubjectPublicKeyInfoFactory;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Date;

record FixtureIdentity(PrivateKey key, X509Certificate certificate) {

    // Public, intentionally predictable test keys. No production key inputs.
    private static KeyPair fixtureKey(String seed, String name) throws GeneralSecurityException, IOException {
        final MessageDigest hash = MessageDigest.getInstance("SHA-256");
        final byte[] material = (seed + "\0" + name).getBytes(StandardCharsets.UTF_8);
        final byte[] digest = hash.digest(material);
        final var secret = new Ed25519PrivateKeyParameters(digest, 0);
        final KeyFactory factory = KeyFactory.getInstance("Ed25519");
        final byte[] pkcs8 = PrivateKeyInfoFactory.createPrivateKeyInfo(secret).getEncoded();
        final byte[] x509 = SubjectPublicKeyInfoFactory.createSubjectPublicKeyInfo(secret.generatePublicKey()).getEncoded();
        final var privateSpec = new PKCS8EncodedKeySpec(pkcs8);
        final var publicSpec = new X509EncodedKeySpec(x509);
        return new KeyPair(factory.generatePublic(publicSpec), factory.generatePrivate(privateSpec));
    }

    static FixtureIdentity root(String seed) throws GeneralSecurityException, IOException, OperatorCreationException {
        final KeyPair pair = fixtureKey(seed, "root");
        final var subject = new X500Name("CN=Para Test Root");
        return issue(subject, pair, subject, pair.getPrivate(), 1, "");
    }

    FixtureIdentity child(String seed, String name, int serial, boolean authority)
            throws GeneralSecurityException, IOException, OperatorCreationException {
        final KeyPair pair = fixtureKey(seed, name);
        final var subject = new X500Name("CN=" + name);
        final X500Name issuer = X500Name.getInstance(certificate.getSubjectX500Principal().getEncoded());
        return issue(subject, pair, issuer, key, serial, authority ? "" : name);
    }

    private static FixtureIdentity issue(X500Name subject, KeyPair pair, X500Name issuer,
                                         PrivateKey signer, int serial, String dns)
            throws GeneralSecurityException, IOException, OperatorCreationException {
        final Date start = Date.from(Instant.parse("2025-01-01T00:00:00Z"));
        final Date end = Date.from(Instant.parse("2045-01-01T00:00:00Z"));
        final var builder = new JcaX509v3CertificateBuilder(issuer, BigInteger.valueOf(serial),
                start, end, subject, pair.getPublic());
        final boolean authority = dns.isEmpty();
        final var constraints = new BasicConstraints(authority);
        final var usage = new KeyUsage(authority ? KeyUsage.keyCertSign | KeyUsage.cRLSign : KeyUsage.digitalSignature);
        builder.addExtension(Extension.basicConstraints, true, constraints);
        builder.addExtension(Extension.keyUsage, true, usage);
        if (!authority) {
            final var host = new GeneralName(GeneralName.dNSName, dns);
            final var names = new GeneralNames(host);
            builder.addExtension(Extension.subjectAlternativeName, false, names);
        }
        final var signerBuilder = new JcaContentSignerBuilder("Ed25519");
        final ContentSigner signature = signerBuilder.build(signer);
        final var converter = new JcaX509CertificateConverter();
        final X509Certificate cert = converter.getCertificate(builder.build(signature));
        return new FixtureIdentity(pair.getPrivate(), cert);
    }
}

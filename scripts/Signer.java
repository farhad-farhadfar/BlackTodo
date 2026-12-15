import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import java.io.FileInputStream;
import java.io.File;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Signs an APK with the debug keystore (v1+v2+v3) or verifies a signed APK. */
public class Signer {
    public static void main(String[] args) throws Exception {
        String cmd = args[0];
        if (cmd.equals("sign")) {
            // args: sign <keystore> <in.apk> <out.apk>
            KeyStore ks = KeyStore.getInstance("PKCS12");
            try (FileInputStream in = new FileInputStream(args[1])) {
                ks.load(in, "android".toCharArray());
            }
            java.security.KeyStore.Entry entry = ks.getEntry(
                    "androiddebugkey",
                    new KeyStore.PasswordProtection("android".toCharArray()));
            if (!(entry instanceof KeyStore.PrivateKeyEntry)) {
                throw new IllegalStateException("debug key not found in keystore");
            }
            PrivateKey key = ((KeyStore.PrivateKeyEntry) entry).getPrivateKey();
            Certificate[] chainArr = ((KeyStore.PrivateKeyEntry) entry).getCertificateChain();
            List<X509Certificate> chain = new ArrayList<>();
            for (Certificate c : chainArr) chain.add((X509Certificate) c);

            ApkSigner.SignerConfig config = new ApkSigner.SignerConfig.Builder(
                    "blacktodo-debug", key, chain).build();
            ApkSigner signer = new ApkSigner.Builder(Collections.singletonList(config))
                    .setInputApk(new File(args[2]))
                    .setOutputApk(new File(args[3]))
                    .setV1SigningEnabled(true)
                    .setV2SigningEnabled(true)
                    .setV3SigningEnabled(true)
                    .build();
            signer.sign();
            System.out.println("signed -> " + args[3]);
        } else if (cmd.equals("verify")) {
            // args: verify <apk>
            ApkVerifier.Result result = new ApkVerifier.Builder(new File(args[1]))
                    .build()
                    .verify();
            System.out.println("verified=" + result.isVerified()
                    + " v1=" + result.isVerifiedUsingV1Scheme()
                    + " v2=" + result.isVerifiedUsingV2Scheme()
                    + " v3=" + result.isVerifiedUsingV3Scheme());
            if (!result.isVerified()) {
                System.out.println("errors: " + result.getErrors());
                System.exit(1);
            }
        } else {
            throw new IllegalArgumentException("unknown command: " + cmd);
        }
    }
}

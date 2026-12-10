// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/security/net/config/RootTrustManagerFactorySpi.java (Apache License 2.0); annotations removed.
// Edits: the JDK security classes are the ones app code is linked to (a2w.jdk.*).
/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.security.net.config;

import android.util.Pair;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.InvalidParameterException;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;
import java.util.Set;
import a2w.jdk.javax.net.ssl.ManagerFactoryParameters;
import a2w.jdk.javax.net.ssl.TrustManager;
import a2w.jdk.javax.net.ssl.TrustManagerFactory;
import a2w.jdk.javax.net.ssl.TrustManagerFactorySpi;


/** @hide */
public class RootTrustManagerFactorySpi extends TrustManagerFactorySpi {
    private ApplicationConfig mApplicationConfig;
    private NetworkSecurityConfig mConfig;

    @Override
    public void engineInit(ManagerFactoryParameters spec)
            throws InvalidAlgorithmParameterException {
        if (!(spec instanceof ApplicationConfigParameters)) {
            throw new InvalidAlgorithmParameterException("Unsupported spec: " +  spec + ". Only "
                    + ApplicationConfigParameters.class.getName() + " supported");

        }
        mApplicationConfig = ((ApplicationConfigParameters) spec).config;
    }

    @Override
    public void engineInit(KeyStore ks) throws KeyStoreException {
        if (ks != null) {
            mApplicationConfig = new ApplicationConfig(new KeyStoreConfigSource(ks));
        } else {
            mApplicationConfig = ApplicationConfig.getDefaultInstance();
        }
    }

    @Override
    public TrustManager[] engineGetTrustManagers() {
        if (mApplicationConfig == null) {
            throw new IllegalStateException("TrustManagerFactory not initialized");
        }
        return new TrustManager[] { mApplicationConfig.getTrustManager() };
    }


    public static final class ApplicationConfigParameters implements ManagerFactoryParameters {
        public final ApplicationConfig config;
        public ApplicationConfigParameters(ApplicationConfig config) {
            this.config = config;
        }
    }
}

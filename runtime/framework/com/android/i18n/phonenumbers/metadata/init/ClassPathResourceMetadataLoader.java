// From AOSP platform/external/libphonenumber@5096f2238258 repackaged/libphonenumber/src/com/android/i18n/phonenumbers/metadata/init/ClassPathResourceMetadataLoader.java (Apache License 2.0); annotations removed;
// the metadata comes from a2w.PhoneNumberData.
/* GENERATED SOURCE. DO NOT MODIFY. */
/*
 * Copyright (C) 2022 The Libphonenumber Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.i18n.phonenumbers.metadata.init;

import com.android.i18n.phonenumbers.MetadataLoader;
import java.io.InputStream;
import a2w.jdk.util.logging.Level;
import a2w.jdk.util.logging.Logger;

/**
 * A {@link MetadataLoader} implementation that reads phone number metadata files as classpath
 * resources.
 * @hide This class is not part of the Android public SDK API
 */
public final class ClassPathResourceMetadataLoader implements MetadataLoader {

  private static final Logger logger =
      Logger.getLogger(ClassPathResourceMetadataLoader.class.getName());

  @Override
  public InputStream loadMetadata(String metadataFileName) {
    // (a2w) the files are embedded in a2w.PhoneNumberData (tools/phonedata.py): TeaVM has no class path resources
    byte[] data = a2w.PhoneNumberData.get(metadataFileName.substring(metadataFileName.lastIndexOf('/') + 1));
    InputStream inputStream = data == null ? null : new java.io.ByteArrayInputStream(data);
    if (inputStream == null) {
      logger.log(Level.WARNING, String.format("File %s not found", metadataFileName));
    }
    return inputStream;
  }
}
// Copyright 2024 The Chromium Authors
// Use of this source code is governed by a BSD-style license that can be
// found in the LICENSE file in the Chromium source tree.

package org.chromium.device.vr;

import android.os.Build;
import org.ungoogled.chromium.picoxr.PicoDefaults;

/** WebXR's JNI device probe, scoped to the PICO distribution. */
public final class XrFeatureStatus {
    // Android XR's feature string is not a prerequisite on PICO OS.
    // Chromium still needs a working runtime and site permission for a session.
    public static boolean isXrDevice() {
        return PicoDefaults.hasAndroidXr() || "Pico".equalsIgnoreCase(Build.MANUFACTURER);
    }
}

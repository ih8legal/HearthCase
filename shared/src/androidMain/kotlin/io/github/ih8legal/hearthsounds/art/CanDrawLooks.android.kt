package io.github.ih8legal.hearthsounds.art

import android.os.Build

actual val canDrawLooks: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

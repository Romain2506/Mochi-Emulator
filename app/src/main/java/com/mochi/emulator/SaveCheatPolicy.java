package com.mochi.emulator;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Local, persistent cheat history for a cartridge save. A sidecar avoids changing
 * the native save format. Never remove the marker when clearing cheats or restoring
 * a state. This is a conservative in-app guard, not proof of an untouched external save.
 */
final class SaveCheatPolicy {
    private final File marker;

    SaveCheatPolicy(File saveFile) {
        marker = new File(saveFile.getParentFile(), saveFile.getName() + ".cheats-used");
    }

    boolean allowsWfc(boolean requested) {
        if (!requested) return false;
        // A missing/unreadable directory cannot establish a clean history.
        String[] entries = marker.getParentFile().list();
        if (entries == null) return false;
        for (String entry : entries) {
            if (entry.equals(marker.getName())) return false;
        }
        return true;
    }

    boolean authorizeCheats(boolean offline, boolean hasCodes) throws IOException {
        if (!offline) return false;
        if (hasCodes && !marker.isFile()) {
            // Persist first, before any code can change the emulated game.
            if (!marker.createNewFile() && !marker.isFile()) {
                throw new IOException("Unable to record cheat history");
            }
            try (FileOutputStream stream = new FileOutputStream(marker, true)) {
                stream.getFD().sync();
            }
        }
        return true;
    }
}

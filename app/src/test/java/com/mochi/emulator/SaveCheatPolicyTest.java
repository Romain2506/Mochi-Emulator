package com.mochi.emulator;

import static org.junit.Assert.*;
import java.io.File;
import java.io.IOException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class SaveCheatPolicyTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void cleanSaveCanUseWfcButNotOnlineCheats() throws IOException {
        File save = new File(folder.getRoot(), "game.sav");
        SaveCheatPolicy policy = new SaveCheatPolicy(save);
        assertTrue(policy.allowsWfc(true));
        assertFalse(policy.allowsWfc(false));
        assertFalse(policy.authorizeCheats(false, true));
        assertTrue(policy.allowsWfc(true));
    }

    @Test public void markerPersistsAcrossRestartAndClearingCodes() throws IOException {
        File save = new File(folder.getRoot(), "game.sav");
        SaveCheatPolicy first = new SaveCheatPolicy(save);
        assertTrue(first.authorizeCheats(true, true));
        assertFalse(first.allowsWfc(true));
        SaveCheatPolicy reopened = new SaveCheatPolicy(save);
        assertTrue(reopened.authorizeCheats(true, false));
        assertFalse(reopened.allowsWfc(true));
        assertTrue(reopened.authorizeCheats(true, true));
        assertFalse(reopened.allowsWfc(true));
    }

    @Test public void cleanAndCheatedSavesAreIndependent() throws IOException {
        SaveCheatPolicy first = new SaveCheatPolicy(new File(folder.getRoot(), "first.sav"));
        SaveCheatPolicy second = new SaveCheatPolicy(new File(folder.getRoot(), "second.sav"));
        assertTrue(second.authorizeCheats(true, false));
        assertTrue(second.allowsWfc(true));
        assertTrue(first.authorizeCheats(true, true));
        assertFalse(first.allowsWfc(true));
        assertTrue(second.allowsWfc(true));
    }

    @Test public void missingHistoryDirectoryFailsClosed() throws IOException {
        SaveCheatPolicy policy = new SaveCheatPolicy(new File(folder.getRoot(), "missing/game.sav"));
        assertFalse(policy.allowsWfc(true));
        try {
            policy.authorizeCheats(true, true);
            fail("Codes must not be applied if history cannot be written");
        } catch (IOException expected) {
            assertFalse(policy.allowsWfc(true));
        }
    }

    @Test public void markerConflictFailsClosed() throws IOException {
        File save = new File(folder.getRoot(), "game.sav");
        assertTrue(new File(folder.getRoot(), "game.sav.cheats-used").mkdir());
        SaveCheatPolicy policy = new SaveCheatPolicy(save);
        assertFalse(policy.allowsWfc(true));
        try {
            policy.authorizeCheats(true, true);
            fail("Codes must not be applied if history cannot be written");
        } catch (IOException expected) {
            assertFalse(policy.allowsWfc(true));
        }
    }
}

package com.bare.launcher;

import static org.junit.Assert.*;

import org.junit.Test;

public class SettingsBackupTest {
    @Test
    public void serializeKeepsTheExistingFormatAndKeyOrder() {
        assertEquals(
                "BLBK\t1\n"
                        + "app_order\tcom.a,com.b\n"
                        + "home_count\t2\n"
                        + "key_map\t183=com.a\n"
                        + "hidden_apps\tcom.x\n",
                SettingsBackup.serialize("com.a,com.b", 2, "183=com.a", "com.x"));
    }

    @Test
    public void serializeSanitizesTabsAndNewlinesWithoutChangingTheFormat() {
        assertEquals(
                "BLBK\t1\napp_order\tcom.a com.b\nhome_count\t1\n"
                        + "key_map\t\nhidden_apps\tcom.x y\n",
                SettingsBackup.serialize("com.a\tcom.b", 1, null, "com.x\ny"));
    }

    @Test
    public void parseReadsKnownFieldsAndIgnoresUnknownFields() {
        SettingsBackup.Parsed parsed = SettingsBackup.parse(
                "BLBK\t1\napp_order\tcom.a,com.b\nhome_count\t6\n"
                        + "future_key\tfuture_value\nhidden_apps\tcom.x\n");

        assertNotNull(parsed);
        assertTrue(parsed.has(SettingsBackup.K_APP_ORDER));
        assertEquals("com.a,com.b", parsed.str(SettingsBackup.K_APP_ORDER));
        assertEquals(6, parsed.intVal(SettingsBackup.K_HOME_COUNT, -1));
        assertEquals("com.x", parsed.str(SettingsBackup.K_HIDDEN));
        assertFalse(parsed.has("future_key") == false);
        assertEquals(9, parsed.intVal("missing", 9));
    }

    @Test
    public void parseAcceptsCrLfAndKeepsEmptyPresentValues() {
        SettingsBackup.Parsed parsed =
                SettingsBackup.parse("BLBK\t1\r\napp_order\t\r\nhome_count\tbad\r\n");

        assertNotNull(parsed);
        assertTrue(parsed.has(SettingsBackup.K_APP_ORDER));
        assertEquals("", parsed.str(SettingsBackup.K_APP_ORDER));
        assertEquals(4, parsed.intVal(SettingsBackup.K_HOME_COUNT, 4));
    }

    @Test
    public void parseRejectsMissingMalformedAndFutureHeaders() {
        assertNull(SettingsBackup.parse(null));
        assertNull(SettingsBackup.parse(""));
        assertNull(SettingsBackup.parse("app_order\tcom.a\n"));
        assertNull(SettingsBackup.parse("BLBK\tnot-a-number\n"));
        assertNull(SettingsBackup.parse("BLBK\t2\n"));
        assertNull(SettingsBackup.parse("OTHER\t1\n"));
    }
}

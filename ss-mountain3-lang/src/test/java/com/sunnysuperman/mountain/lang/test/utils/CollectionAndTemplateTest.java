package com.sunnysuperman.mountain.lang.test.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;
import com.sunnysuperman.mountain.lang.utils.Colls;
import com.sunnysuperman.mountain.lang.utils.IOUtil;
import com.sunnysuperman.mountain.lang.utils.Obj;
import com.sunnysuperman.mountain.lang.utils.PlaceholderUtil;
import com.sunnysuperman.mountain.lang.utils.Types;

class CollectionAndTemplateTest {
    @Test
    void deduplicatesInEncounterOrderAndRetainsListMutability() {
        List<String> actual = Colls.removeDuplicate(Arrays.asList("a", null, "a", "b", null));
        assertEquals(Arrays.asList("a", null, "b"), actual);
        actual.add("c");
        assertEquals(4, actual.size());
        assertNull(Colls.removeDuplicate(null));
    }

    @Test
    void identifiesAddsKeepsAndRemovesUsingEqualityOrACustomComparator() {
        var difference = Colls.compare(List.of("a", "b"), List.of("b", "c"));
        assertEquals(List.of("a"), difference.getRemoves());
        assertEquals(List.of("b"), difference.getKeeps());
        assertEquals(List.of("c"), difference.getAdds());
        var custom = Colls.compare(List.of("A", "B"), List.of("b", "c"), String::equalsIgnoreCase);
        assertEquals(List.of("A"), custom.getRemoves());
        assertEquals(List.of("b"), custom.getKeeps());
        assertEquals(List.of("c"), custom.getAdds());
    }

    @Test
    void compilesMultipleTokensAndConfigurableMissingValues() {
        Map<String, Object> context = Map.of("name", "mountain", "version", 3);
        assertEquals("mountain 3!", PlaceholderUtil.compile("${name} ${version}${missing}!", context));
        var retained = new PlaceholderUtil.CompileOptions().setRetainKeyIfNull(true);
        assertEquals("${missing}", PlaceholderUtil.compile("${missing}", context, retained));
        var custom = new PlaceholderUtil.CompileOptions().setStartToken("[[").setEndToken("]]");
        assertEquals("hello mountain", PlaceholderUtil.compile("hello [[name]]", context, custom));
        assertEquals("plain", PlaceholderUtil.compile("plain", context));
        assertEquals("", PlaceholderUtil.compile("", context));
        assertNull(PlaceholderUtil.compile(null, context));
        assertThrows(UnexpectedException.class, () -> PlaceholderUtil.compile("${}", context));
        assertThrows(UnexpectedException.class, () -> PlaceholderUtil.compile("${missing", context));
    }

    @Test
    void readsContinuationPropertiesWithoutLosingFollowingEntries() throws IOException {
        String text = "# comment\nname=mountain\njoined=one\\\n two\n\nversion=3\n";
        var input = new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
        assertEquals(Map.of("name", "mountain", "joined", "onetwo", "version", "3"),
                IOUtil.readProperties(input, StandardCharsets.UTF_8, false));
    }

    @Test
    void recognizesEmptyStringsAndCollections() {
        assertTrue(Obj.isEmpty(""));
        assertFalse(Obj.isEmpty("text"));
        assertTrue(Obj.isEmpty(List.of()));
        assertFalse(Obj.isEmpty(List.of("text")));
    }

    @Test
    void locatesTheRequestedGenericSuperclass() {
        var type = Types.findParameterizedType(StringContainer.class, Container.class);
        assertEquals(String.class, type.getActualTypeArguments()[0]);
        assertNull(Types.findParameterizedType(Object.class, Container.class));
    }

    static class Container<T> {
    }

    static class StringContainer extends Container<String> {
    }
}

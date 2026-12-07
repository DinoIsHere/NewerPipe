package org.schabi.newpipe.player;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Regression tests for {@code activity_player_queue_control.xml} layout variants.
 * <p>
 * Data binding resolves a view that is missing from a layout variant to {@code null}, so a view
 * referenced in {@link PlayQueueActivity} but declared in only one variant produces a
 * {@code NullPointerException} at runtime in the other variants. This happened in landscape for
 * {@code queue_total_duration}, which crashed {@code onProgressUpdate}.
 */
public class PlayQueueLayoutParityTest {

    /**
     * Views intentionally declared in only some layout variants, and therefore guarded by
     * explicit {@code null} checks in the code that uses them.
     */
    private static final Set<String> VARIANT_SPECIFIC_VIEWS = new HashSet<>(Arrays.asList(
            "anchor",
            "control_pane",
            "playback_controls",
            "playback_controls_bottom",
            "playback_controls_top"
    ));

    private static final String ACTIVITY_CLASS =
            "src/main/java/org/schabi/newpipe/player/PlayQueueActivity.java";

    private static final String LAYOUT_NAME = "activity_player_queue_control.xml";

    private static final Pattern BINDING_ACCESS =
            Pattern.compile("queueControlBinding\\.([a-zA-Z][a-zA-Z0-9]*)");

    private static final Pattern VIEW_ID =
            Pattern.compile("^@\\+?id/([a-zA-Z0-9_]+)$");

    @Test
    public void queueTotalDurationIsDeclaredInEveryLayoutVariant() throws IOException {
        final Map<String, Set<String>> idsByVariant = readQueueLayoutIds();

        assertTrue("expected at least the portrait and landscape layout variants of "
                + LAYOUT_NAME + ", found " + idsByVariant.keySet(),
                idsByVariant.size() >= 2);

        final Set<String> withoutView = new TreeSet<>();
        for (final Map.Entry<String, Set<String>> variant : idsByVariant.entrySet()) {
            if (!variant.getValue().contains("queue_total_duration")) {
                withoutView.add(variant.getKey() + " (" + variant.getValue().size() + " ids)");
            }
        }

        if (!withoutView.isEmpty()) {
            fail("queue_total_duration is missing from " + withoutView
                    + "; PlayQueueActivity.updateQueueTime() sets it on every progress update,"
                    + " so a missing view crashes onProgressUpdate with a NullPointerException."
                    + " Declare it in the layout variant or return early when it is null.");
        }
    }

    @Test
    public void allViewsUsedByPlayQueueActivityAreDeclaredInEveryLayoutVariant()
            throws IOException {
        final Set<String> usedIds = queueActivityUsedViewIds();
        assertFalse("no view was found in " + ACTIVITY_CLASS,
                usedIds.isEmpty());
        assertTrue("queue_total_duration is not used by " + ACTIVITY_CLASS,
                usedIds.contains("queue_total_duration"));

        final Set<String> missing = new TreeSet<>();
        for (final Map.Entry<String, Set<String>> variant : readQueueLayoutIds().entrySet()) {
            final Set<String> absent = new TreeSet<>(usedIds);
            absent.removeAll(variant.getValue());
            absent.removeAll(VARIANT_SPECIFIC_VIEWS);
            for (final String id : absent) {
                missing.add(id + " (missing in " + variant.getKey() + ")");
            }
        }

        if (!missing.isEmpty()) {
            fail("PlayQueueActivity uses views that some layout variants do not declare, which"
                    + " makes the generated data binding field null there and crashes on use: "
                    + missing + ". Add the view to the layout variant, or null-check it and add"
                    + " it to VARIANT_SPECIFIC_VIEWS in this test.");
        }
    }

    /**
     * Reads the id of every view declared in each {@link #LAYOUT_NAME} variant.
     *
     * @return the declared element ids, keyed by the name of the resource directory
     * @throws IOException if the layout files cannot be read
     */
    private static Map<String, Set<String>> readQueueLayoutIds() throws IOException {
        final File resDir = resDir();
        final Map<String, Set<String>> idsByVariant = new LinkedHashMap<>();

        final File[] layoutDirs = resDir.listFiles(file ->
                file.isDirectory() && file.getName().startsWith("layout"));
        if (layoutDirs == null) {
            fail("could not list the layout directories of " + resDir.getAbsolutePath());
            return idsByVariant;
        }
        Arrays.sort(layoutDirs);

        for (final File dir : layoutDirs) {
            final File layout = new File(dir, LAYOUT_NAME);
            if (layout.isFile()) {
                idsByVariant.put(dir.getName(), readViewIds(layout));
            }
        }
        return idsByVariant;
    }

    /**
     * Reads every {@code android:id} declared in the given layout file.
     *
     * @param layout the layout file to read
     * @return the ids declared in the layout, without their {@code @+id/} prefix
     * @throws IOException if the file cannot be parsed
     */
    private static Set<String> readViewIds(final File layout) throws IOException {
        final Set<String> ids = new LinkedHashSet<>();
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(
                    "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            final Document document = factory.newDocumentBuilder().parse(layout);
            final NodeList elements = document.getElementsByTagName("*");
            for (int i = 0; i < elements.getLength(); i++) {
                final String id = ((Element) elements.item(i))
                        .getAttributeNS("http://schemas.android.com/apk/res/android", "id");
                final Matcher matcher = VIEW_ID.matcher(id);
                if (matcher.matches()) {
                    ids.add(matcher.group(1));
                }
            }
        } catch (final ParserConfigurationException | org.xml.sax.SAXException e) {
            throw new IOException("could not parse " + layout.getAbsolutePath(), e);
        }
        return ids;
    }

    /**
     * Collects the layout ids of all views that {@link PlayQueueActivity} uses through data
     * binding, by converting the camelCase binding field names to the snake_case resource ids.
     *
     * @return the snake_case ids used by the activity
     * @throws IOException if the activity source cannot be read
     */
    private static Set<String> queueActivityUsedViewIds() throws IOException {
        final File source = new File(activityDir(), ACTIVITY_CLASS);
        final String code = new String(Files.readAllBytes(source.toPath()),
                StandardCharsets.UTF_8);

        final Set<String> usedIds = new LinkedHashSet<>();
        final Matcher matcher = BINDING_ACCESS.matcher(code);
        while (matcher.find()) {
            final String field = matcher.group(1);
            if (!"getRoot".equals(field)) {
                usedIds.add(toSnakeCase(field));
            }
        }
        return usedIds;
    }

    /**
     * Converts a data binding field name to the layout id it is generated from.
     *
     * @param field a camelCase binding field name
     * @return the snake_case layout id
     */
    private static String toSnakeCase(final String field) {
        return field.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Finds the directory of the {@code app} module, which is the working directory of unit tests
     * and also the project root when the tests are started from there.
     *
     * @return the module directory
     */
    private static File activityDir() {
        final File module = new File("").getAbsoluteFile();
        final File app = new File(module, "app");
        return new File(app, ACTIVITY_CLASS).isFile() ? app : module;
    }

    /**
     * Locates the {@code res} directory of the {@code app} module.
     *
     * @return the resource directory
     */
    private static File resDir() {
        final File res = new File(activityDir(), "src/main/res");
        if (!res.isDirectory()) {
            fail("could not find the resource directory at " + res.getAbsolutePath());
        }
        return res;
    }
}

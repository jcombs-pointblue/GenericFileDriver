package com.pointblue.idm.genfile.format.image;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.pointblue.idm.genfile.format.image.ImageProcessor.ImageResult;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.model.Schema;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ImageProcessorTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void resizesToMaxEdgeAndEncodesJpeg() throws Exception {
        Path png = writePng(200, 100, Color.BLUE);
        Map<String, String> raw = new HashMap<>();
        raw.put("image.resizeMode", "MAX_EDGE");
        raw.put("image.maxEdge", "50");
        raw.put("image.outputFormat", "jpeg");
        raw.put("image.maxOutputBytes", "50000");
        ImageSettings settings = ImageSettings.fromRaw(raw);
        ImageResult result = new ImageProcessor(settings).process(png);
        assertEquals(50, result.width());
        assertEquals(25, result.height());
        assertEquals(200, result.sourceWidth());
        assertEquals(100, result.sourceHeight());
        assertTrue(result.content().length > 0);
        assertTrue(result.content().length <= 50000);
        assertEquals("image/jpeg", result.mediaType());
    }

    @Test
    public void rejectsOversizedInput() throws Exception {
        Path png = writePng(10, 10, Color.RED);
        Map<String, String> raw = new HashMap<>();
        raw.put("image.maxInputBytes", "10");
        ImageSettings settings = ImageSettings.fromRaw(raw);
        try {
            new ImageProcessor(settings).process(png);
            fail("expected IOException");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("maxInputBytes"));
        }
    }

    @Test
    public void decoderEmitsOneRecordWithAliases() throws Exception {
        Path png = writePng(64, 64, Color.GREEN);
        ImageSettings settings = ImageSettings.fromRaw(Collections.emptyMap());
        Schema schema = new Schema(Arrays.asList(
                "contentBase64", "imageWidth", "imageHeight", "fileName", "mediaType"));
        try (ImageRecordDecoder dec = new ImageRecordDecoder(settings)) {
            dec.open(png, schema);
            Record r = dec.read();
            assertTrue(r.getText("contentBase64").isPresent());
            assertEquals("64", r.getText("imageWidth").get());
            assertEquals("64", r.getText("imageHeight").get());
            assertTrue(r.getText("fileName").get().endsWith(".png"));
            assertEquals(null, dec.read());
        }
    }

    private Path writePng(int w, int h, Color color) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(color);
            g.fillRect(0, 0, w, h);
        } finally {
            g.dispose();
        }
        Path p = tmp.newFile("img-" + w + "x" + h + ".png").toPath();
        ImageIO.write(img, "png", p.toFile());
        assertTrue(Files.size(p) > 0);
        return p;
    }
}

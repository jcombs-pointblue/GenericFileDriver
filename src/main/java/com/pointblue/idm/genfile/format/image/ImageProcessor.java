/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package com.pointblue.idm.genfile.format.image;

import com.pointblue.idm.genfile.format.image.ImageSettings.OutputFormat;
import com.pointblue.idm.genfile.format.image.ImageSettings.ResizeMode;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.Objects;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/** Decode, optionally resize, and re-encode images under configured budgets. */
public final class ImageProcessor {
    private final ImageSettings settings;

    public ImageProcessor(ImageSettings settings) {
        this.settings = Objects.requireNonNull(settings);
    }

    public ImageResult process(Path path) throws IOException {
        long size = Files.size(path);
        if (settings.maxInputBytes() > 0 && size > settings.maxInputBytes()) {
            throw new IOException("Image exceeds maxInputBytes: " + size + " > " + settings.maxInputBytes());
        }
        byte[] inputBytes = Files.readAllBytes(path);
        return processBytes(inputBytes, path.getFileName().toString());
    }

    public ImageResult processBytes(byte[] inputBytes, String fileName) throws IOException {
        if (settings.maxInputBytes() > 0 && inputBytes.length > settings.maxInputBytes()) {
            throw new IOException(
                    "Image exceeds maxInputBytes: " + inputBytes.length + " > " + settings.maxInputBytes());
        }

        try (InputStream bin = new ByteArrayInputStream(inputBytes);
                ImageInputStream iis = ImageIO.createImageInputStream(bin)) {
            if (iis == null) {
                throw new IOException("Unable to open image stream for " + fileName);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new IOException("Unsupported or unreadable image: " + fileName);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                int srcW = reader.getWidth(0);
                int srcH = reader.getHeight(0);
                long pixels = (long) srcW * (long) srcH;
                if (settings.maxPixels() > 0 && pixels > settings.maxPixels()) {
                    throw new IOException("Image exceeds maxPixels: " + pixels + " > " + settings.maxPixels());
                }
                String srcFormat = reader.getFormatName() == null ? "unknown" : reader.getFormatName().toLowerCase(Locale.ROOT);
                ImageReadParam param = reader.getDefaultReadParam();
                BufferedImage src = reader.read(0, param);

                int outW = srcW;
                int outH = srcH;
                BufferedImage scaled = src;
                if (settings.resizeMode() == ResizeMode.MAX_EDGE && settings.maxEdge() > 0) {
                    float scale = scaleForMaxEdge(srcW, srcH, settings.maxEdge());
                    if (scale < 1.0f) {
                        outW = Math.max(1, Math.round(srcW * scale));
                        outH = Math.max(1, Math.round(srcH * scale));
                        scaled = resize(src, outW, outH);
                    }
                } else if (settings.resizeMode() == ResizeMode.BOX
                        && settings.boxWidth() > 0
                        && settings.boxHeight() > 0) {
                    outW = settings.boxWidth();
                    outH = settings.boxHeight();
                    scaled = resize(src, outW, outH);
                }

                String outFormat = resolveOutputFormat(srcFormat);
                byte[] encoded = encodeWithBudget(scaled, outFormat);
                return new ImageResult(
                        encoded,
                        mediaType(outFormat),
                        outFormat,
                        srcFormat,
                        outW,
                        outH,
                        srcW,
                        srcH,
                        inputBytes.length);
            } finally {
                reader.dispose();
            }
        }
    }

    private static float scaleForMaxEdge(int w, int h, int maxEdge) {
        int longest = Math.max(w, h);
        if (longest <= maxEdge) {
            return 1.0f;
        }
        return (float) maxEdge / (float) longest;
    }

    private static BufferedImage resize(BufferedImage src, int w, int h) {
        Image tmp = src.getScaledInstance(w, h, Image.SCALE_SMOOTH);
        int type = src.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage dst = new BufferedImage(w, h, type);
        Graphics2D g = dst.createGraphics();
        try {
            g.drawImage(tmp, 0, 0, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    private String resolveOutputFormat(String srcFormat) {
        if (settings.outputFormat() == OutputFormat.KEEP) {
            if ("jpg".equals(srcFormat) || "jpeg".equals(srcFormat)) {
                return "jpg";
            }
            if ("png".equals(srcFormat)) {
                return "png";
            }
            // default safe re-encode
            return "jpg";
        }
        if (settings.outputFormat() == OutputFormat.PNG) {
            return "png";
        }
        return "jpg";
    }

    private byte[] encodeWithBudget(BufferedImage image, String format) throws IOException {
        if ("png".equals(format) || settings.maxOutputBytes() <= 0) {
            byte[] once = encode(image, format, settings.jpegQuality());
            if (settings.maxOutputBytes() > 0 && once.length > settings.maxOutputBytes()) {
                throw new IOException(
                        "Encoded image exceeds maxOutputBytes: " + once.length + " > " + settings.maxOutputBytes());
            }
            return once;
        }
        // JPEG quality ladder
        float q = settings.jpegQuality();
        byte[] best = null;
        while (q >= 0.05f) {
            byte[] encoded = encode(image, "jpg", q);
            best = encoded;
            if (encoded.length <= settings.maxOutputBytes()) {
                return encoded;
            }
            q -= 0.1f;
        }
        throw new IOException(
                "Unable to encode JPEG under maxOutputBytes="
                        + settings.maxOutputBytes()
                        + " (smallest="
                        + (best == null ? -1 : best.length)
                        + ")");
    }

    private static byte[] encode(BufferedImage image, String format, float jpegQuality) throws IOException {
        String writerFormat = "jpg".equals(format) ? "jpg" : format;
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(writerFormat);
        if (!writers.hasNext()) {
            writers = ImageIO.getImageWritersByFormatName("jpeg");
        }
        if (!writers.hasNext()) {
            throw new IOException("No ImageWriter for format " + format);
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if ("jpg".equals(writerFormat) || "jpeg".equals(writerFormat)) {
                if (param.canWriteCompressed()) {
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(jpegQuality);
                }
                // JPEG writer often requires RGB without alpha
                if (image.getColorModel().hasAlpha()) {
                    BufferedImage rgb =
                            new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = rgb.createGraphics();
                    try {
                        g.drawImage(image, 0, 0, java.awt.Color.WHITE, null);
                    } finally {
                        g.dispose();
                    }
                    image = rgb;
                }
            }
            writer.write(null, new IIOImage(image, null, null), param);
            ios.flush();
        } finally {
            writer.dispose();
        }
        return baos.toByteArray();
    }

    private static String mediaType(String format) {
        if ("png".equals(format)) {
            return "image/png";
        }
        return "image/jpeg";
    }

    /** Immutable processing result. */
    public static final class ImageResult {
        private final byte[] content;
        private final String mediaType;
        private final String outputFormat;
        private final String sourceFormat;
        private final int width;
        private final int height;
        private final int sourceWidth;
        private final int sourceHeight;
        private final long sourceFileSize;

        public ImageResult(
                byte[] content,
                String mediaType,
                String outputFormat,
                String sourceFormat,
                int width,
                int height,
                int sourceWidth,
                int sourceHeight,
                long sourceFileSize) {
            this.content = content;
            this.mediaType = mediaType;
            this.outputFormat = outputFormat;
            this.sourceFormat = sourceFormat;
            this.width = width;
            this.height = height;
            this.sourceWidth = sourceWidth;
            this.sourceHeight = sourceHeight;
            this.sourceFileSize = sourceFileSize;
        }

        public byte[] content() {
            return content;
        }

        public String mediaType() {
            return mediaType;
        }

        public String outputFormat() {
            return outputFormat;
        }

        public String sourceFormat() {
            return sourceFormat;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        public int sourceWidth() {
            return sourceWidth;
        }

        public int sourceHeight() {
            return sourceHeight;
        }

        public long sourceFileSize() {
            return sourceFileSize;
        }
    }
}

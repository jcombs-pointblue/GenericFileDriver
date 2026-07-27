package info.vancauwenberge.filedriver.filereader.image;

import com.novell.nds.dirxml.driver.Trace;
import com.novell.nds.dirxml.driver.xds.Constraint;
import com.novell.nds.dirxml.driver.xds.DataType;
import com.novell.nds.dirxml.driver.xds.EnumConstraint;
import com.novell.nds.dirxml.driver.xds.Parameter;
import com.novell.nds.dirxml.driver.xds.XDSParameterException;
import com.novell.xml.util.Base64Codec;
import info.vancauwenberge.filedriver.SysoutTrace;
import info.vancauwenberge.filedriver.api.AbstractStrategy;
import info.vancauwenberge.filedriver.api.IFileReadStrategy;
import info.vancauwenberge.filedriver.exception.ReadException;
import info.vancauwenberge.filedriver.filepublisher.IPublisher;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTranscoder;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ImageFileReader extends AbstractStrategy implements IFileReadStrategy {
   protected static final String FIELD_IMAGE_BYTES = "imageBytes";
   protected static final String FIELD_IMAGE_HEIGHT = "imageHeight";
   protected static final String FIELD_IMAGE_WIDTH = "imageWidth";
   protected static final String FIELD_IMAGE_FORMAT = "imageFormat";
   protected static final String FIELD_SRC_HEIGHT = "srcHeight";
   protected static final String FIELD_SRC_WIDTH = "srcWidth";
   protected static final String FIELD_SRC_FORMAT = "srcFormat";
   private Trace trace;
   private boolean resize;
   private int resizeHeight;
   private int resizeWidth;
   private boolean transcode;
   private String transcodeTargetFormat;
   private ImageInputStream inputStream = null;
   private boolean includeImageMeta;
   private Color paddingColor;
   private boolean resizeExact;

   @Override
   public void init(Trace trace, Map<String, Parameter> driverParams, IPublisher publisher) throws XDSParameterException {
      if (trace.getTraceLevel() > 3) {
         trace.trace("ImageFileReader.init() driverParams:" + driverParams, 3);
      }

      this.trace = trace;
      this.includeImageMeta = getBoolValueFor(ImageFileReader.Parameters.IMAGE_META, driverParams);
      this.resize = getBoolValueFor(ImageFileReader.Parameters.RESIZE, driverParams);
      if (this.resize) {
         this.resizeHeight = Math.max(0, getIntValueFor(ImageFileReader.Parameters.RESIZE_HEIGTH, driverParams));
         this.resizeWidth = Math.max(0, getIntValueFor(ImageFileReader.Parameters.RESIZE_WIDTH, driverParams));
      }

      if (this.resize && this.resizeHeight == 0 && this.resizeWidth == 0) {
         trace.trace("WARN: Both width and height are <=0. Disabling resizing", 1);
         this.resize = false;
      }

      if (this.resize) {
         this.resizeExact = "EXACT".equals(getStringValueFor(ImageFileReader.Parameters.RESIZE_RESIZE_MODE, driverParams));
         if (this.resizeExact && (this.resizeHeight == 0 || this.resizeWidth == 0)) {
            trace.trace("WARN: Width or height are <=0. Changing resize mode to from 'EXACT' to 'Max dimensions(DYNAMIC)'", 1);
            this.resizeExact = false;
         }

         if (!this.resizeExact) {
            boolean doPadding = "PADDING".equals(getStringValueFor(ImageFileReader.Parameters.RESIZE_RESIZE_PADDING, driverParams));
            if (doPadding) {
               String colorStr = getStringValueFor(ImageFileReader.Parameters.RESIZE_RESIZE_PADDING_COLOR, driverParams);
               if (colorStr != null) {
                  String trimmedColor = colorStr.trim();
                  if (trimmedColor.length() == 6) {
                     String colorR = trimmedColor.substring(0, 2);
                     String colorG = trimmedColor.substring(2, 4);
                     String colorB = trimmedColor.substring(4, 6);
                     this.paddingColor = new Color(Integer.parseInt(colorR, 16), Integer.parseInt(colorG, 16), Integer.parseInt(colorB, 16));
                  }
               }

               if (this.paddingColor == null) {
                  trace.trace("WARN: Invalid padding color:" + colorStr + ". Falling black to 000000 (black)", 1);
                  this.paddingColor = new Color(0, 0, 0);
               }
            }
         }
      }

      this.transcode = getBoolValueFor(ImageFileReader.Parameters.TRANSCODE, driverParams);
      if (this.transcode) {
         this.transcodeTargetFormat = getStringValueFor(ImageFileReader.Parameters.TRANSCODE_FORMAT, driverParams);
      }
   }

   @Override
   public void openFile(File f) throws ReadException {
      try {
         this.inputStream = ImageIO.createImageInputStream(f);
      } catch (Exception e1) {
         this.trace.trace("Exception while reading image:" + e1.getMessage(), 1);
         throw new ReadException("Exception while reading image:" + e1.getMessage(), e1);
      }
   }

   @Override
   public Map<String, String> readRecord() throws ReadException {
      if (this.inputStream != null) {
         try {
            return this.getImageDataMap();
         } catch (NoSuchElementException e) {
            this.trace.trace("Unsupported image type:" + e.getMessage(), 1);
            throw new ReadException("Unsupported image type.", e);
         } catch (IOException e) {
            this.trace.trace("IOException while reading image:" + e.getMessage(), 1);
            throw new ReadException("IOException while reading image.", e);
         } finally {
            try {
               this.close();
            } catch (Exception var10) {
            }
         }
      } else {
         return null;
      }
   }

   @Override
   public void close() throws ReadException {
      if (this.inputStream != null) {
         try {
            this.inputStream.close();
            this.inputStream = null;
         } catch (IOException e1) {
            this.trace.trace("Exception while closing image stream:" + e1.getMessage(), 1);
            throw new ReadException("Exception while closing image stream:" + e1.getMessage(), e1);
         }
      }
   }

   @Override
   public <E extends Enum<?> & AbstractStrategy.IStrategyParameters> Class<E> getParametersEnum() {
      return (Class<E>)ImageFileReader.Parameters.class;
   }

   @Override
   public String[] getActualSchema() {
      return new String[]{"imageBytes", "imageHeight", "imageWidth", "imageFormat", "srcFormat", "srcHeight", "srcWidth"};
   }

   private BufferedImage resize(BufferedImage image, int width, int height, ImageTypeSpecifier sourceType) {
      Image tmp = image.getScaledInstance(width, height, 4);
      BufferedImage resized;
      if (this.paddingColor != null) {
         resized = sourceType.createBufferedImage(this.resizeWidth, this.resizeHeight);
      } else {
         resized = sourceType.createBufferedImage(width, height);
      }

      Graphics2D g2d = resized.createGraphics();
      if (this.paddingColor != null) {
         g2d.setBackground(this.paddingColor);
         g2d.setColor(this.paddingColor);
         g2d.fillRect(0, 0, this.resizeWidth, this.resizeHeight);
         g2d.drawImage(tmp, (this.resizeWidth - width) / 2, (this.resizeHeight - height) / 2, this.paddingColor, null);
      } else {
         g2d.drawImage(tmp, 0, 0, null, null);
      }

      g2d.dispose();
      return resized;
   }

   private ImageTranscoder getTranscoder(ImageReader imgReader, Iterator<ImageWriter> writerIter) {
      while (writerIter.hasNext()) {
         ImageWriter aWriter = writerIter.next();
         Iterator<ImageTranscoder> transcoders = ImageIO.getImageTranscoders(imgReader, aWriter);
         if (transcoders.hasNext()) {
            this.trace.trace("Transcoder found.");
            return transcoders.next();
         }
      }

      return null;
   }

   private ImageTranscoder getMetaDataTranscoder(ImageReader imgReader, ImageTypeSpecifier imageSrcDestType) throws IOException, ReadException {
      if (this.transcodeTargetFormat == null) {
         return null;
      }

      Iterator<ImageWriter> writers = ImageIO.getImageWriters(imageSrcDestType, this.transcodeTargetFormat);
      ImageTranscoder transcoder = this.getTranscoder(imgReader, writers);
      if (transcoder == null) {
         Iterator<ImageWriter> writers2 = ImageIO.getImageWritersByFormatName(this.transcodeTargetFormat);
         transcoder = this.getTranscoder(imgReader, writers2);
      }

      return transcoder;
   }

   private Map<String, String> getImageDataMap() throws ReadException, IOException {
      Map<String, String> result = new HashMap<>();
      ImageReader imgReader = ImageIO.getImageReaders(this.inputStream).next();
      this.trace.trace("Reading image of type:" + imgReader.getFormatName());
      result.put("srcFormat", imgReader.getFormatName());
      imgReader.setInput(this.inputStream, false, false);
      ImageTypeSpecifier imageSrcDestType = imgReader.getRawImageType(0);
      if (imageSrcDestType == null) {
         imageSrcDestType = imgReader.getImageTypes(0).next();
      }

      ImageReadParam imageReadParams = imgReader.getDefaultReadParam();
      imageReadParams.setDestinationType(imageSrcDestType);
      BufferedImage img = imgReader.read(0, imageReadParams);
      int imgWidth = imgReader.getWidth(0);
      int imgHeight = imgReader.getHeight(0);
      result.put("srcWidth", Integer.toString(imgWidth));
      result.put("srcHeight", Integer.toString(imgHeight));
      BufferedImage scaledImage;
      if (this.resize) {
         int desiredWidth = this.resizeWidth;
         int desiredHeight = this.resizeHeight;
         if (!this.resizeExact) {
            if (desiredWidth == 0) {
               desiredWidth = imgWidth * desiredHeight / imgHeight;
            } else if (desiredHeight == 0) {
               desiredHeight = imgHeight * desiredWidth / imgWidth;
            } else {
               float ratioX = (float)desiredWidth / imgWidth;
               float ratioY = (float)desiredHeight / imgHeight;
               if (ratioX <= ratioY) {
                  desiredHeight = (int)(imgHeight * ratioX);
               } else {
                  desiredWidth = (int)(imgWidth * ratioY);
               }
            }
         }

         if (this.paddingColor == null) {
            result.put("imageWidth", Integer.toString(desiredWidth));
            result.put("imageHeight", Integer.toString(desiredHeight));
         } else {
            result.put("imageWidth", Integer.toString(this.resizeWidth));
            result.put("imageHeight", Integer.toString(this.resizeHeight));
         }

         scaledImage = this.resize(img, desiredWidth, desiredHeight, imageSrcDestType);
      } else {
         result.put("imageWidth", Integer.toString(imgWidth));
         result.put("imageHeight", Integer.toString(imgHeight));
         scaledImage = img;
      }

      ImageWriter imgWriter;
      if (this.transcode) {
         Iterator<ImageWriter> writers = ImageIO.getImageWriters(imageSrcDestType, this.transcodeTargetFormat);
         if (writers.hasNext()) {
            imgWriter = writers.next();
         } else {
            Iterator<ImageWriter> writers2 = ImageIO.getImageWritersByFormatName(this.transcodeTargetFormat);
            if (!writers2.hasNext()) {
               throw new ReadException("No image writer found for format " + this.transcodeTargetFormat);
            }

            imgWriter = writers2.next();
         }

         result.put("imageFormat", this.transcodeTargetFormat);
      } else {
         imgWriter = ImageIO.getImageWriter(imgReader);
         result.put("imageFormat", imgReader.getFormatName());
      }

      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      ImageOutputStream imageos = ImageIO.createImageOutputStream(baos);
      imgWriter.setOutput(imageos);
      IIOMetadata srcImageMetaData = imgReader.getImageMetadata(0);
      if (this.includeImageMeta && srcImageMetaData.isStandardMetadataFormatSupported()) {
         Element metaTree = (Element)srcImageMetaData.getAsTree("javax_imageio_1.0");
         this.printSubtree(metaTree, 0);
      }

      ImageWriteParam writeParams = imgWriter.getDefaultWriteParam();
      writeParams.setDestinationType(ImageTypeSpecifier.createFromRenderedImage(scaledImage));
      ImageTranscoder metaDataTranscoder = this.getMetaDataTranscoder(imgReader, imageSrcDestType);
      IIOMetadata destImageMetaData;
      if (metaDataTranscoder != null) {
         destImageMetaData = metaDataTranscoder.convertImageMetadata(srcImageMetaData, imageSrcDestType, writeParams);
      } else {
         destImageMetaData = srcImageMetaData;
      }

      IIOImage image = new IIOImage(scaledImage, null, destImageMetaData);
      imgWriter.write(destImageMetaData, image, writeParams);
      imageos.close();
      baos.flush();
      baos.close();
      imgWriter.dispose();
      imgReader.dispose();
      byte[] imgBytes = baos.toByteArray();
      result.put("imageBytes", new String(Base64Codec.encode(imgBytes)));
      return result;
   }

   private void printSubtree(Element metaTree, int i) {
      for (int j = 0; j < i; j++) {
         System.out.print("  ");
      }

      System.out.println(metaTree.getTagName());
      NodeList children = metaTree.getChildNodes();

      for (int j = 0; j < children.getLength(); j++) {
         this.printSubtree((Element)children.item(j), i + 1);
      }
   }

   public static void main(String[] args) {
      Trace.registerImpl(SysoutTrace.class, 0.0);
      ImageFileReader ifr = new ImageFileReader();
      ifr.resize = true;
      ifr.resizeHeight = 0;
      ifr.resizeWidth = 100;
      ifr.transcode = true;
      ifr.transcodeTargetFormat = "jpg";
      ifr.trace = new Trace(">");

      try {
         ifr.openFile(new File(args[0]));
         Map<String, String> record = ifr.readRecord();
         System.out.println(record);
         ifr.close();
         OutputStream out = null;

         try {
            out = new BufferedOutputStream(new FileOutputStream(args[1]));
            byte[] bytes = Base64.getDecoder().decode(record.get("imageBytes"));
            out.write(bytes);
         } catch (Exception e) {
            e.printStackTrace();
         } finally {
            if (out != null) {
               out.close();
            }
         }
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   protected enum Parameters implements AbstractStrategy.IStrategyParameters {
      RESIZE {
         @Override
         public String getParameterName() {
            return "imgReader_resize";
         }

         @Override
         public String getDefaultValue() {
            return "false";
         }

         @Override
         public DataType getDataType() {
            return DataType.BOOLEAN;
         }
      },
      TRANSCODE {
         @Override
         public String getParameterName() {
            return "imgReader_transcode";
         }

         @Override
         public String getDefaultValue() {
            return "false";
         }

         @Override
         public DataType getDataType() {
            return DataType.BOOLEAN;
         }
      },
      TRANSCODE_FORMAT {
         @Override
         public String getParameterName() {
            return "imgReader_transcodeFormat";
         }

         @Override
         public String getDefaultValue() {
            return "png";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }

         @Override
         public Constraint[] getConstraints() {
            EnumConstraint cons = new EnumConstraint(String.CASE_INSENSITIVE_ORDER);
            cons.addLiterals(ImageIO.getWriterFormatNames());
            return new Constraint[]{cons};
         }
      },
      RESIZE_HEIGTH {
         @Override
         public String getParameterName() {
            return "imgReader_resizeY";
         }

         @Override
         public String getDefaultValue() {
            return "0";
         }

         @Override
         public DataType getDataType() {
            return DataType.INT;
         }
      },
      RESIZE_WIDTH {
         @Override
         public String getParameterName() {
            return "imgReader_resizeX";
         }

         @Override
         public String getDefaultValue() {
            return "0";
         }

         @Override
         public DataType getDataType() {
            return DataType.INT;
         }
      },
      RESIZE_RESIZE_MODE {
         @Override
         public String getParameterName() {
            return "imgReader_resizeMode";
         }

         @Override
         public String getDefaultValue() {
            return "DYNAMIC";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }

         @Override
         public Constraint[] getConstraints() {
            EnumConstraint cons = new EnumConstraint();
            cons.addLiteral("DYNAMIC");
            cons.addLiteral("EXACT");
            return new Constraint[]{cons};
         }
      },
      RESIZE_RESIZE_PADDING {
         @Override
         public String getParameterName() {
            return "imgReader_resizePadding";
         }

         @Override
         public String getDefaultValue() {
            return "NOPADDING";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }

         @Override
         public Constraint[] getConstraints() {
            EnumConstraint cons = new EnumConstraint();
            cons.addLiteral("PADDING");
            cons.addLiteral("NOPADDING");
            return new Constraint[]{cons};
         }
      },
      RESIZE_RESIZE_PADDING_COLOR {
         @Override
         public String getParameterName() {
            return "imgReader_resizePaddingColor";
         }

         @Override
         public String getDefaultValue() {
            return "FFFFFF";
         }

         @Override
         public DataType getDataType() {
            return DataType.STRING;
         }
      },
      IMAGE_META {
         @Override
         public String getParameterName() {
            return "imgReader_includeMeta";
         }

         @Override
         public String getDefaultValue() {
            return "false";
         }

         @Override
         public DataType getDataType() {
            return DataType.BOOLEAN;
         }
      };

      Parameters() {
      }

      @Override
      public abstract String getParameterName();

      @Override
      public abstract String getDefaultValue();

      @Override
      public abstract DataType getDataType();

      @Override
      public Constraint[] getConstraints() {
         return null;
      }
   }
}

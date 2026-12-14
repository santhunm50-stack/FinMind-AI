package com.finmind.finmind.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;

@Service
public class ReceiptService {

    public Map<String, Object> scanReceipt(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload a receipt image.");
        }

        String contentType = file.getContentType();

        if (contentType == null ||
                !contentType.startsWith("image/")) {
            throw new IllegalArgumentException(
                    "Please upload a valid receipt image.");
        }

        File originalFile = null;
        File enhancedFile = null;
        File thresholdFile = null;

        try {

            BufferedImage originalImage =
                    ImageIO.read(file.getInputStream());

            if (originalImage == null) {
                throw new IllegalArgumentException(
                        "Unsupported image. Please upload JPG or PNG.");
            }

            // Create temporary image files
            originalFile = File.createTempFile(
                    "finmind-original-", ".png");

            enhancedFile = File.createTempFile(
                    "finmind-enhanced-", ".png");

            thresholdFile = File.createTempFile(
                    "finmind-threshold-", ".png");

            // Save original image
            ImageIO.write(originalImage, "png", originalFile);

            // Improve image quality
            BufferedImage enhancedImage =
                    enhanceImage(originalImage);

            ImageIO.write(
                    enhancedImage, "png", enhancedFile);

            // Create black and white version
            BufferedImage thresholdImage =
                    createThresholdImage(enhancedImage);

            ImageIO.write(
                    thresholdImage, "png", thresholdFile);

            // Perform multiple OCR attempts
            String originalText =
                    performOCR(originalFile, 6);

            String enhancedText =
                    performOCR(enhancedFile, 6);

            String thresholdText =
                    performOCR(thresholdFile, 11);

            // Select the best extracted text
            String extractedText = chooseBestText(
                    originalText,
                    enhancedText,
                    thresholdText
            );

            // Extract receipt details
            String merchant = extractMerchant(extractedText);

            AmountResult amountResult =
                    extractAmount(extractedText);

            String date = extractDate(extractedText);

            String category = detectCategory(
                    merchant + " " + extractedText
            );

            Map<String, Object> result =
                    new HashMap<>();

            result.put(
                    "message",
                    "Receipt scanned successfully!"
            );

            result.put("merchant", merchant);

            result.put(
                    "amount",
                    amountResult.amount
            );

            result.put(
                    "amountNeedsVerification",
                    amountResult.needsVerification
            );

            result.put(
                    "amountSource",
                    amountResult.source
            );

            result.put("date", date);

            result.put("category", category);

            result.put(
                    "extractedText",
                    extractedText
            );

            return result;

        } catch (TesseractException e) {

            throw new RuntimeException(
                    "OCR failed. Please upload a clearer receipt.",
                    e
            );

        } catch (Exception e) {

            throw new RuntimeException(
                    "Receipt scanning failed: " + e.getMessage(),
                    e
            );

        } finally {

            deleteTemporaryFile(originalFile);
            deleteTemporaryFile(enhancedFile);
            deleteTemporaryFile(thresholdFile);
        }
    }

    // --------------------------------------------------
    // IMAGE ENHANCEMENT
    // --------------------------------------------------

    private BufferedImage enhanceImage(
            BufferedImage original) {

        int width = original.getWidth();
        int height = original.getHeight();

        // Upscale small receipts
        double scale = 2.0;

        if (width > 2500 || height > 3500) {
            scale = 1.0;
        }

        int newWidth = (int) (width * scale);
        int newHeight = (int) (height * scale);

        BufferedImage resized = new BufferedImage(
                newWidth,
                newHeight,
                BufferedImage.TYPE_BYTE_GRAY
        );

        Graphics2D graphics = resized.createGraphics();

        graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );

        graphics.setRenderingHint(
                RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY
        );

        graphics.drawImage(
                original,
                0,
                0,
                newWidth,
                newHeight,
                null
        );

        graphics.dispose();

        // Improve grayscale contrast
        ColorConvertOp grayscale = new ColorConvertOp(
                ColorSpace.getInstance(ColorSpace.CS_GRAY),
                null
        );

        BufferedImage gray = new BufferedImage(
                newWidth,
                newHeight,
                BufferedImage.TYPE_BYTE_GRAY
        );

        grayscale.filter(resized, gray);

        return gray;
    }

    // --------------------------------------------------
    // BLACK AND WHITE IMAGE
    // --------------------------------------------------

    private BufferedImage createThresholdImage(
            BufferedImage image) {

        int width = image.getWidth();
        int height = image.getHeight();

        BufferedImage result = new BufferedImage(
                width,
                height,
                BufferedImage.TYPE_BYTE_BINARY
        );

        int threshold = 165;

        for (int y = 0; y < height; y++) {

            for (int x = 0; x < width; x++) {

                int rgb = image.getRGB(x, y);

                int red = (rgb >> 16) & 0xff;
                int green = (rgb >> 8) & 0xff;
                int blue = rgb & 0xff;

                int brightness =
                        (red + green + blue) / 3;

                if (brightness > threshold) {
                    result.setRGB(
                            x, y, Color.WHITE.getRGB());
                } else {
                    result.setRGB(
                            x, y, Color.BLACK.getRGB());
                }
            }
        }

        return result;
    }

    // --------------------------------------------------
    // TESSERACT OCR
    // --------------------------------------------------

    private String performOCR(
            File imageFile,
            int pageSegmentationMode)
            throws TesseractException {

        Tesseract tesseract = new Tesseract();

        tesseract.setDatapath("./tessdata");
        tesseract.setLanguage("eng");

        tesseract.setPageSegMode(
                pageSegmentationMode
        );

        tesseract.setVariable(
                "preserve_interword_spaces",
                "1"
        );

        return tesseract.doOCR(imageFile);
    }

    // --------------------------------------------------
    // SELECT BEST OCR RESULT
    // --------------------------------------------------

    private String chooseBestText(
            String original,
            String enhanced,
            String threshold) {

        String bestText = original;
        int bestScore = calculateTextScore(original);

        int enhancedScore =
                calculateTextScore(enhanced);

        if (enhancedScore > bestScore) {
            bestText = enhanced;
            bestScore = enhancedScore;
        }

        int thresholdScore =
                calculateTextScore(threshold);

        if (thresholdScore > bestScore) {
            bestText = threshold;
        }

        return bestText == null ? "" : bestText;
    }

    private int calculateTextScore(String text) {

        if (text == null || text.isBlank()) {
            return 0;
        }

        int score = text.length();

        String value = text.toLowerCase();

        String[] importantWords = {
                "total",
                "grand",
                "amount",
                "payable",
                "subtotal",
                "tax",
                "invoice",
                "receipt",
                "date"
        };

        for (String word : importantWords) {

            if (value.contains(word)) {
                score += 100;
            }
        }

        return score;
    }

    // --------------------------------------------------
    // MERCHANT EXTRACTION
    // --------------------------------------------------

    private String extractMerchant(String text) {

        if (text == null || text.isBlank()) {
            return "Unknown Merchant";
        }

        String[] lines = text.split("\\R");

        for (String line : lines) {

            line = line.trim();

            if (line.length() < 3) {
                continue;
            }

            String value = line.toLowerCase();

            if (value.contains("address")
                    || value.contains("receipt")
                    || value.contains("invoice")
                    || value.contains("gstin")
                    || value.contains("phone")
                    || value.contains("tel")
                    || value.matches(".*\\d{5,}.*")) {

                continue;
            }

            return line;
        }

        return "Unknown Merchant";
    }

    // --------------------------------------------------
    // FINAL AMOUNT EXTRACTION
    // --------------------------------------------------

    private static class AmountResult {

        BigDecimal amount;
        boolean needsVerification;
        String source;

        AmountResult(
                BigDecimal amount,
                boolean needsVerification,
                String source) {

            this.amount = amount;
            this.needsVerification = needsVerification;
            this.source = source;
        }
    }

    private AmountResult extractAmount(String text) {

        if (text == null || text.isBlank()) {

            return new AmountResult(
                    BigDecimal.ZERO,
                    true,
                    "Amount not detected"
            );
        }

        String[] lines = text.split("\\R");

        // Higher priority labels are checked first.
        String[][] priorityLabels = {

                {
                    "grand\\s*total",
                    "total\\s*payable",
                    "amount\\s*payable",
                    "net\\s*amount",
                    "amount\\s*paid",
                    "balance\\s*due",
                    "bill\\s*total"
                },

                {
                    "total\\s*amount",
                    "invoice\\s*total",
                    "final\\s*total",
                    "total"
                }
        };

        for (String[] labels : priorityLabels) {

            List<AmountCandidate> candidates =
                    new ArrayList<>();

            for (int i = 0; i < lines.length; i++) {

                String line = lines[i].trim();

                if (line.isEmpty()) {
                    continue;
                }

                String lower = line.toLowerCase();

                // Exclude amounts that should not be
                // considered the final payable amount.
                if (lower.matches(
                        ".*\\b(sub\\s*total|subtotal|tax|cgst|sgst|igst|vat|discount|saving|change|cash\\s*back)\\b.*")) {

                    continue;
                }

                for (String label : labels) {

                    Pattern labelPattern =
                            Pattern.compile(
                                    "(?i)\\b" + label + "\\b"
                            );

                    Matcher labelMatcher =
                            labelPattern.matcher(line);

                    if (labelMatcher.find()) {

                        String remaining =
                                line.substring(
                                        labelMatcher.end()
                                );

                        BigDecimal amount =
                                findAmount(remaining);

                        // Some receipts print the label
                        // and amount on separate lines.
                        if (amount == null &&
                                i + 1 < lines.length) {

                            amount = findAmount(
                                    lines[i + 1]
                            );
                        }

                        if (amount != null &&
                                amount.compareTo(
                                        BigDecimal.ZERO) > 0) {

                            candidates.add(
                                    new AmountCandidate(
                                            amount,
                                            label
                                    )
                            );
                        }

                        break;
                    }
                }
            }

            if (!candidates.isEmpty()) {

                // Prefer the last matching final-total
                // candidate when multiple totals exist.
                AmountCandidate selected =
                        candidates.get(
                                candidates.size() - 1
                        );

                return new AmountResult(
                        selected.amount,
                        false,
                        selected.label
                );
            }
        }

        // No reliable total label was found.
        // Do not guess using an unrelated number.
        return new AmountResult(
                BigDecimal.ZERO,
                true,
                "Final amount not confidently detected"
        );
    }

    private static class AmountCandidate {

        BigDecimal amount;
        String label;

        AmountCandidate(
                BigDecimal amount,
                String label) {

            this.amount = amount;
            this.label = label;
        }
    }

    // --------------------------------------------------
    // FIND AMOUNT IN TEXT
    // --------------------------------------------------

    private BigDecimal findAmount(String text) {

        if (text == null || text.isBlank()) {
            return null;
        }

        String cleaned = text
                .replace("₹", "")
                .replace("Rs.", "")
                .replace("Rs", "")
                .replace("INR", "")
                .replace(":", " ")
                .trim();

        Pattern pattern = Pattern.compile(
                "(?<!\\d)(\\d{1,3}(?:,\\d{2,3})+|\\d+)(?:\\.(\\d{1,2}))?(?!\\d)"
        );

        Matcher matcher = pattern.matcher(cleaned);

        BigDecimal lastAmount = null;

        while (matcher.find()) {

            try {

                String whole = matcher.group(1)
                        .replace(",", "");

                String decimal = matcher.group(2);

                String number = whole;

                if (decimal != null) {
                    number += "." + decimal;
                }

                BigDecimal amount =
                        new BigDecimal(number);

                if (amount.compareTo(
                        BigDecimal.ZERO) > 0) {

                    lastAmount = amount;
                }

            } catch (NumberFormatException ignored) {
                // Ignore invalid OCR number.
            }
        }

        return lastAmount;
    }

    // --------------------------------------------------
    // DATE EXTRACTION
    // --------------------------------------------------

    private String extractDate(String text) {

        Pattern pattern = Pattern.compile(
                "\\b(\\d{2}[-/]\\d{2}[-/]\\d{4})\\b"
        );

        Matcher matcher = pattern.matcher(text);

        while (matcher.find()) {

            String value = matcher.group(1);

            try {

                DateTimeFormatter formatter =
                        DateTimeFormatter.ofPattern(
                                "dd-MM-yyyy"
                        );

                LocalDate date = LocalDate.parse(
                        value.replace("/", "-"),
                        formatter
                );

                return date.toString();

            } catch (Exception ignored) {
                // Try another date if available.
            }
        }

        return "Date not detected";
    }

    // --------------------------------------------------
    // CATEGORY DETECTION
    // --------------------------------------------------

    private String detectCategory(String text) {

        String value = text.toLowerCase();

        if (containsAny(value,
                "restaurant", "hotel", "cafe",
                "coffee", "food", "pizza", "burger",
                "bakery", "swiggy", "zomato",
                "dining")) {

            return "Food";
        }

        if (containsAny(value,
                "supermarket", "shopping", "mall",
                "mart", "grocery", "store",
                "retail", "amazon", "flipkart",
                "clothing")) {

            return "Shopping";
        }

        if (containsAny(value,
                "petrol", "fuel", "gas station",
                "diesel", "uber", "ola", "taxi",
                "bus", "train", "metro",
                "transport")) {

            return "Transport";
        }

        if (containsAny(value,
                "pharmacy", "medical", "hospital",
                "clinic", "medicine", "doctor",
                "healthcare", "apollo")) {

            return "Healthcare";
        }

        if (containsAny(value,
                "cinema", "movie", "theatre",
                "entertainment", "netflix",
                "bookmyshow", "gaming")) {

            return "Entertainment";
        }

        if (containsAny(value,
                "school", "college", "university",
                "education", "course", "tuition",
                "books", "stationery")) {

            return "Education";
        }

        if (containsAny(value,
                "electricity", "water bill",
                "internet", "broadband",
                "mobile recharge", "telephone",
                "utility bill")) {

            return "Utilities";
        }

        return "Other";
    }

    private boolean containsAny(
            String text,
            String... keywords) {

        for (String keyword : keywords) {

            if (text.contains(keyword)) {
                return true;
            }
        }

        return false;
    }

    // --------------------------------------------------
    // TEMPORARY FILE CLEANUP
    // --------------------------------------------------

    private void deleteTemporaryFile(File file) {

        if (file != null && file.exists()) {
            file.delete();
        }
    }
}
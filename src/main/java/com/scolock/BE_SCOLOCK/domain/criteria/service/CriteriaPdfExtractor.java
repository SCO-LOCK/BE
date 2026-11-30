package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObject;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.pdfbox.util.Matrix;
import org.apache.pdfbox.util.Vector;

final class CriteriaPdfExtractor {

    private static final Set<String> UNSUPPORTED_TYPES = Set.of("EmbeddedFile", "Filespec", "RichMediaContent");
    private static final Set<String> UNSUPPORTED_SUBTYPES = Set.of(
            "Image", "FileAttachment", "RichMedia", "Movie", "Sound", "Screen", "3D", "PS", "Type3");

    private CriteriaPdfExtractor() {}

    static String extract(byte[] bytes) throws IOException {
        if (bytes.length < 5 || !new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
            throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
        }
        try (var input = new RandomAccessReadBuffer(bytes);
             PDDocument document = new PDFParser(input).parse(false)) {
            if (document.isEncrypted()) {
                throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
            }
            validateStructure(document.getDocumentCatalog().getCOSObject());
            String text = new TextOnlyStripper().getText(document);
            if (text.isBlank()) {
                throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
            }
            return text;
        } catch (InvalidPasswordException e) {
            throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
        }
    }

    // Include nested form resources, annotations and document-level attachment name trees.
    private static void validateStructure(COSDictionary catalog) {
        Set<COSBase> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        var pending = new ArrayDeque<COSBase>();
        pending.add(catalog);
        while (!pending.isEmpty()) {
            COSBase value = pending.removeLast();
            if (!visited.add(value)) {
                continue;
            }
            if (value instanceof COSObject reference) {
                COSBase target = reference.getObject();
                if (target == null) {
                    throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
                }
                pending.add(target);
            } else if (value instanceof COSArray array) {
                array.forEach(pending::add);
            } else if (value instanceof COSDictionary dictionary) {
                if (UNSUPPORTED_TYPES.contains(dictionary.getNameAsString(COSName.TYPE, ""))
                        || UNSUPPORTED_SUBTYPES.contains(dictionary.getNameAsString(COSName.SUBTYPE, ""))
                        || dictionary.containsKey(COSName.EMBEDDED_FILES) || dictionary.containsKey(COSName.EF)
                        || dictionary.containsKey(COSName.ACRO_FORM) || dictionary.containsKey(COSName.PATTERN_TYPE)) {
                    throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
                }
                pending.addAll(dictionary.getValues());
            }
        }
    }

    private static final class TextOnlyStripper extends PDFTextStripper {
        private boolean hasPageText;

        @Override
        protected void startPage(PDPage page) throws IOException {
            super.startPage(page);
            hasPageText = false;
        }

        @Override
        protected void writeString(String text, List<TextPosition> positions) throws IOException {
            hasPageText |= !text.isBlank();
            super.writeString(text, positions);
        }

        @Override
        protected void endPage(PDPage page) throws IOException {
            if (page.hasContents() && !hasPageText) {
                throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
            }
            super.endPage(page);
        }

        @Override
        protected void showGlyph(Matrix matrix, PDFont font, int code, Vector displacement) throws IOException {
            if (font.toUnicode(code) == null) {
                throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
            }
            super.showGlyph(matrix, font, code, displacement);
        }

        @Override
        protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
            if ("BI".equals(operator.getName())) {
                throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
            }
            if ("Do".equals(operator.getName()) && (operands.size() != 1
                    || !(operands.getFirst() instanceof COSName name) || getResources() == null
                    || !(getResources().getXObject(name) instanceof PDFormXObject) || getLevel() >= 50)) {
                throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
            }
            super.processOperator(operator, operands);
        }

        @Override
        protected void operatorException(Operator operator, List<COSBase> operands, IOException failure)
                throws IOException {
            throw failure;
        }
    }
}

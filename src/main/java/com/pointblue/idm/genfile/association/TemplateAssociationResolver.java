/*
 * Copyright (c) 2026 Point Blue and contributors.
 * Based on concepts from the Generic File Driver by Stefaan Van Cauwenberge (MPL-2.0).
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.pointblue.idm.genfile.association;

import com.pointblue.idm.genfile.model.FieldValue;
import com.pointblue.idm.genfile.model.Record;
import com.pointblue.idm.genfile.spi.AssociationResolver;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves association / src-dn from simple templates:
 * {@code ${fieldName}}, {@code ${fileName}}, {@code ${fileNameSansExt}}, {@code ${filePath}}.
 */
public final class TemplateAssociationResolver implements AssociationResolver {
    private static final Pattern TOKEN = Pattern.compile("\\$\\{([^}]+)\\}");

    private final String associationTemplate;
    private final String sourceDnTemplate;

    public TemplateAssociationResolver(String associationTemplate, String sourceDnTemplate) {
        this.associationTemplate = associationTemplate == null ? "" : associationTemplate.trim();
        this.sourceDnTemplate = sourceDnTemplate == null ? "" : sourceDnTemplate.trim();
    }

    @Override
    public Optional<String> association(Record record, Path sourceFile) {
        return eval(associationTemplate, record, sourceFile);
    }

    @Override
    public Optional<String> sourceDn(Record record, Path sourceFile) {
        Optional<String> v = eval(sourceDnTemplate, record, sourceFile);
        return v.map(s -> s.replaceAll("[+=,\\.\\\\]", "-"));
    }

    private static Optional<String> eval(String template, Record record, Path sourceFile) {
        if (template.isEmpty()) {
            return Optional.empty();
        }
        Matcher m = TOKEN.matcher(template);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key = m.group(1).trim();
            String replacement = resolveToken(key, record, sourceFile);
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement == null ? "" : replacement));
        }
        m.appendTail(sb);
        String out = sb.toString().trim();
        return out.isEmpty() ? Optional.empty() : Optional.of(out);
    }

    private static String resolveToken(String key, Record record, Path sourceFile) {
        if ("fileName".equals(key)) {
            return sourceFile == null ? "" : sourceFile.getFileName().toString();
        }
        if ("filePath".equals(key)) {
            return sourceFile == null ? "" : sourceFile.toString();
        }
        if ("fileNameSansExt".equals(key)) {
            if (sourceFile == null) {
                return "";
            }
            String n = sourceFile.getFileName().toString();
            int dot = n.lastIndexOf('.');
            return dot > 0 ? n.substring(0, dot) : n;
        }
        Optional<FieldValue> fv = record.get(key);
        if (!fv.isPresent() || fv.get().isNull()) {
            return "";
        }
        if (fv.get().isBinary()) {
            return "";
        }
        String t = fv.get().asText();
        return t == null ? "" : t;
    }
}

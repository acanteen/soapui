/*
 * SoapUI, Copyright (C) 2004-2022 SmartBear Software
 *
 * Licensed under the EUPL, Version 1.1 or - as soon as they will be approved by the European Commission - subsequent 
 * versions of the EUPL (the "Licence"); 
 * You may not use this work except in compliance with the Licence. 
 * You may obtain a copy of the Licence at: 
 * 
 * http://ec.europa.eu/idabc/eupl 
 * 
 * Unless required by applicable law or agreed to in writing, software distributed under the Licence is 
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either 
 * express or implied. See the Licence for the specific language governing permissions and limitations 
 * under the Licence. 
 */
package com.eviware.soapui.support.components;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Finds every match of a query in a text. Used by {@link IncrementalFindBar}; free of Swing so it can run on a
 * background thread and be unit tested.
 * <p>
 * Works on multi-megabyte payloads without copying them: case-insensitive search compares characters in place
 * instead of lower-casing the whole text.
 */
public final class TextSearch {
    /**
     * Stop collecting after this many matches; the count is then shown as "1,000,000+".
     */
    public static final int MAX_MATCHES = 1_000_000;

    private static final int CANCEL_CHECK_INTERVAL = 1 << 16;

    private TextSearch() {
    }

    public static final class Options {
        public final boolean matchCase;
        public final boolean wholeWord;
        public final boolean regex;

        public Options(boolean matchCase, boolean wholeWord, boolean regex) {
            this.matchCase = matchCase;
            this.wholeWord = wholeWord;
            this.regex = regex;
        }
    }

    /**
     * Match positions, sorted by start offset. Matches never overlap.
     */
    public static final class Matches {
        public static final Matches NONE = new Matches(new int[0], new int[0], 0, false, null);

        private final int[] starts;
        private final int[] ends;
        private final int count;
        private final boolean truncated;
        private final String error;

        Matches(int[] starts, int[] ends, int count, boolean truncated, String error) {
            this.starts = starts;
            this.ends = ends;
            this.count = count;
            this.truncated = truncated;
            this.error = error;
        }

        static Matches error(String message) {
            return new Matches(new int[0], new int[0], 0, false, message);
        }

        public int size() {
            return count;
        }

        public int start(int index) {
            return starts[index];
        }

        public int end(int index) {
            return ends[index];
        }

        /**
         * True when there were more than {@link #MAX_MATCHES} matches and the rest were not collected.
         */
        public boolean isTruncated() {
            return truncated;
        }

        /**
         * The regular expression error, or null.
         */
        public String getError() {
            return error;
        }

        /**
         * Index of the first match starting at or after offset, wrapping to 0; -1 if there are no matches.
         */
        public int firstAtOrAfter(int offset) {
            if (count == 0) {
                return -1;
            }
            int ix = Arrays.binarySearch(starts, 0, count, offset);
            if (ix < 0) {
                ix = -ix - 1;
            }
            return ix >= count ? 0 : ix;
        }

        /**
         * Index of the last match starting before offset, wrapping to the last match; -1 if there are no matches.
         */
        public int lastBefore(int offset) {
            if (count == 0) {
                return -1;
            }
            int ix = firstAtOrAfter(offset);
            if (ix == 0 && starts[0] >= offset) {
                return count - 1;
            }
            if (ix == 0) {
                // wrapped: every match starts before offset
                return count - 1;
            }
            return ix - 1;
        }

        /**
         * Index of the first match that ends after offset (used to find the matches in the visible part of the
         * editor); count if there is none.
         */
        public int firstEndingAfter(int offset) {
            int lo = 0;
            int hi = count;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (ends[mid] <= offset) {
                    lo = mid + 1;
                } else {
                    hi = mid;
                }
            }
            return lo;
        }
    }

    public static Matches findAll(CharSequence text, String query, Options options) {
        return findAll(text, query, options, null);
    }

    /**
     * Finds all non-overlapping matches. Returns {@link Matches#NONE} if cancelled is set while searching.
     */
    public static Matches findAll(CharSequence text, String query, Options options, AtomicBoolean cancelled) {
        if (text == null || query == null || query.isEmpty()) {
            return Matches.NONE;
        }
        if (options.regex) {
            return findRegex(text, query, options, cancelled);
        }
        return findPlain(text, query, options, cancelled);
    }

    private static Matches findPlain(CharSequence text, String query, Options options, AtomicBoolean cancelled) {
        Collector collector = new Collector();
        int n = query.length();
        int last = text.length() - n;
        String stringText = text instanceof String ? (String) text : null;

        char first = query.charAt(0);
        char firstLower = Character.toLowerCase(first);
        char firstUpper = Character.toUpperCase(first);

        for (int i = 0; i <= last; i++) {
            if ((i & (CANCEL_CHECK_INTERVAL - 1)) == 0 && cancelled != null && cancelled.get()) {
                return Matches.NONE;
            }
            if (options.matchCase && stringText != null) {
                i = stringText.indexOf(query, i);
                if (i < 0) {
                    break;
                }
            } else {
                char c = text.charAt(i);
                if (options.matchCase) {
                    if (c != first || !regionMatches(text, i, query, false)) {
                        continue;
                    }
                } else if ((c != firstLower && c != firstUpper && Character.toLowerCase(c) != firstLower)
                        || !regionMatches(text, i, query, true)) {
                    continue;
                }
            }
            if (options.wholeWord && !isWholeWord(text, i, i + n)) {
                continue;
            }
            if (!collector.add(i, i + n)) {
                break;
            }
            i += n - 1;
        }
        return collector.toMatches();
    }

    private static Matches findRegex(CharSequence text, String query, Options options, AtomicBoolean cancelled) {
        Pattern pattern;
        try {
            pattern = compile(query, options);
        } catch (PatternSyntaxException e) {
            return Matches.error(e.getDescription());
        }
        Collector collector = new Collector();
        Matcher matcher = pattern.matcher(text);
        int checks = 0;
        int from = 0;
        while (from <= text.length() && matcher.find(from)) {
            if ((++checks & 1023) == 0 && cancelled != null && cancelled.get()) {
                return Matches.NONE;
            }
            int start = matcher.start();
            int end = matcher.end();
            if (end == start) {
                // empty matches (e.g. "x*") cannot be highlighted or stepped through
                from = end + 1;
                continue;
            }
            if (!collector.add(start, end)) {
                break;
            }
            from = end;
        }
        return collector.toMatches();
    }

    /**
     * The pattern used for a regular expression search with the given options.
     */
    public static Pattern compile(String query, Options options) {
        String expression = options.wholeWord ? "\\b(?:" + query + ")\\b" : query;
        int flags = options.matchCase ? Pattern.MULTILINE : Pattern.MULTILINE | Pattern.CASE_INSENSITIVE
                | Pattern.UNICODE_CASE;
        return Pattern.compile(expression, flags);
    }

    private static boolean regionMatches(CharSequence text, int offset, String query, boolean ignoreCase) {
        if (text instanceof String) {
            return ((String) text).regionMatches(ignoreCase, offset, query, 0, query.length());
        }
        for (int j = 0; j < query.length(); j++) {
            char a = text.charAt(offset + j);
            char b = query.charAt(j);
            if (a == b) {
                continue;
            }
            if (!ignoreCase || (Character.toUpperCase(a) != Character.toUpperCase(b)
                    && Character.toLowerCase(a) != Character.toLowerCase(b))) {
                return false;
            }
        }
        return true;
    }

    static boolean isWholeWord(CharSequence text, int start, int end) {
        return (start == 0 || !isWordChar(text.charAt(start - 1)))
                && (end >= text.length() || !isWordChar(text.charAt(end)));
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static final class Collector {
        private int[] starts = new int[64];
        private int[] ends = new int[64];
        private int count;
        private boolean truncated;

        boolean add(int start, int end) {
            if (count == MAX_MATCHES) {
                truncated = true;
                return false;
            }
            if (count == starts.length) {
                int size = Math.min(MAX_MATCHES, starts.length * 2);
                starts = Arrays.copyOf(starts, size);
                ends = Arrays.copyOf(ends, size);
            }
            starts[count] = start;
            ends[count] = end;
            count++;
            return true;
        }

        Matches toMatches() {
            return count == 0 ? Matches.NONE : new Matches(starts, ends, count, truncated, null);
        }
    }
}

package com.dtc.framework.beans.util;

import com.dtc.api.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 字符串工具类
 * 提供常用的字符串操作方法
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class StringUtils {

    /**
     * 检查字符串是否为空（null 或空字符串）
     */
    public static boolean isEmpty(@Nullable CharSequence str) {
        return str == null || str.length() == 0;
    }

    /**
     * 检查字符串是否不为空
     */
    public static boolean hasText(@Nullable CharSequence str) {
        return str != null && str.length() > 0 && containsText(str);
    }

    /**
     * 检查字符串是否包含非空白字符
     */
    private static boolean containsText(CharSequence str) {
        int strLen = str.length();
        for (int i = 0; i < strLen; i++) {
            if (!Character.isWhitespace(str.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查字符串是否为空白（null、空字符串或只包含空白字符）
     */
    public static boolean isBlank(@Nullable CharSequence str) {
        if (isEmpty(str)) {
            return true;
        }
        int strLen = str.length();
        for (int i = 0; i < strLen; i++) {
            if (!Character.isWhitespace(str.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 去除字符串两端的空白字符
     */
    @Nullable
    public static String trimWhitespace(@Nullable String str) {
        if (str == null) {
            return null;
        }
        return str.trim();
    }

    /**
     * 去除字符串两端的所有空白字符（包括换行符等）
     */
    @Nullable
    public static String trimAllWhitespace(@Nullable String str) {
        if (str == null) {
            return null;
        }
        if (str.isEmpty()) {
            return str;
        }
        int len = str.length();
        int st = 0;
        while ((st < len) && Character.isWhitespace(str.charAt(st))) {
            st++;
        }
        while ((st < len) && Character.isWhitespace(str.charAt(len - 1))) {
            len--;
        }
        return ((st > 0) || (len < str.length())) ? str.substring(st, len) : str;
    }

    /**
     * 去除字符串开头的空白字符
     */
    @Nullable
    public static String trimLeadingWhitespace(@Nullable String str) {
        if (str == null) {
            return null;
        }
        if (str.isEmpty()) {
            return str;
        }
        int len = str.length();
        int st = 0;
        while ((st < len) && Character.isWhitespace(str.charAt(st))) {
            st++;
        }
        return st > 0 ? str.substring(st) : str;
    }

    /**
     * 去除字符串结尾的空白字符
     */
    @Nullable
    public static String trimTrailingWhitespace(@Nullable String str) {
        if (str == null) {
            return null;
        }
        if (str.isEmpty()) {
            return str;
        }
        int len = str.length();
        while ((len > 0) && Character.isWhitespace(str.charAt(len - 1))) {
            len--;
        }
        return len < str.length() ? str.substring(0, len) : str;
    }

    /**
     * 将字符串数组用指定分隔符连接
     */
    @Nullable
    public static String arrayToDelimitedString(@Nullable Object[] arr, @Nullable String delim) {
        if (arr == null || arr.length == 0) {
            return "";
        }
        if (arr.length == 1) {
            return String.valueOf(arr[0]);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) {
                sb.append(delim != null ? delim : ",");
            }
            sb.append(arr[i]);
        }
        return sb.toString();
    }

    /**
     * 将集合用指定分隔符连接
     */
    @Nullable
    public static String collectionToDelimitedString(@Nullable Collection<?> coll, @Nullable String delim) {
        if (coll == null || coll.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Object obj : coll) {
            if (!first) {
                sb.append(delim != null ? delim : ",");
            }
            sb.append(obj);
            first = false;
        }
        return sb.toString();
    }

    /**
     * 将字符串按指定分隔符分割为数组
     */
    public static String[] delimitedListToStringArray(@Nullable String str, @Nullable String delimiter) {
        if (str == null) {
            return new String[0];
        }
        if (delimiter == null) {
            return new String[]{str};
        }
        if (str.isEmpty()) {
            return new String[0];
        }
        List<String> result = new ArrayList<>();
        int pos = 0;
        int delPos;
        while ((delPos = str.indexOf(delimiter, pos)) != -1) {
            result.add(str.substring(pos, delPos));
            pos = delPos + delimiter.length();
        }
        if (pos <= str.length()) {
            result.add(str.substring(pos));
        }
        return result.toArray(new String[0]);
    }

    /**
     * 将字符串按逗号分割为数组
     */
    public static String[] commaDelimitedListToStringArray(@Nullable String str) {
        return delimitedListToStringArray(str, ",");
    }

    /**
     * 将字符串数组转换为逗号分隔的字符串
     */
    @Nullable
    public static String arrayToCommaDelimitedString(@Nullable Object[] arr) {
        return arrayToDelimitedString(arr, ",");
    }

    /**
     * 将集合转换为逗号分隔的字符串
     */
    @Nullable
    public static String collectionToCommaDelimitedString(@Nullable Collection<?> coll) {
        return collectionToDelimitedString(coll, ",");
    }

    /**
     * 检查字符串是否以指定前缀开头（忽略大小写）
     */
    public static boolean startsWithIgnoreCase(@Nullable String str, @Nullable String prefix) {
        if (str == null || prefix == null) {
            return false;
        }
        if (str.startsWith(prefix)) {
            return true;
        }
        if (str.length() < prefix.length()) {
            return false;
        }
        String lcStr = str.substring(0, prefix.length()).toLowerCase();
        String lcPrefix = prefix.toLowerCase();
        return lcStr.equals(lcPrefix);
    }

    /**
     * 检查字符串是否以指定后缀结尾（忽略大小写）
     */
    public static boolean endsWithIgnoreCase(@Nullable String str, @Nullable String suffix) {
        if (str == null || suffix == null) {
            return false;
        }
        if (str.endsWith(suffix)) {
            return true;
        }
        if (str.length() < suffix.length()) {
            return false;
        }
        String lcStr = str.substring(str.length() - suffix.length()).toLowerCase();
        String lcSuffix = suffix.toLowerCase();
        return lcStr.equals(lcSuffix);
    }

    /**
     * 替换字符串中的占位符 {0}, {1} 等
     */
    @Nullable
    public static String replace(@Nullable String inString, @Nullable String oldPattern, @Nullable String newPattern) {
        if (inString == null || oldPattern == null || newPattern == null) {
            return inString;
        }
        if (oldPattern.isEmpty()) {
            return inString;
        }
        int index = inString.indexOf(oldPattern);
        if (index == -1) {
            return inString;
        }
        int capacity = inString.length();
        if (newPattern.length() > oldPattern.length()) {
            capacity += 16;
        }
        StringBuilder sb = new StringBuilder(capacity);
        int pos = 0;
        int patLen = oldPattern.length();
        while (index >= 0) {
            sb.append(inString, pos, index);
            sb.append(newPattern);
            pos = index + patLen;
            index = inString.indexOf(oldPattern, pos);
        }
        sb.append(inString.substring(pos));
        return sb.toString();
    }

    /**
     * 删除字符串中所有出现的指定子字符串
     */
    @Nullable
    public static String delete(@Nullable String inString, @Nullable String pattern) {
        return replace(inString, pattern, "");
    }

    /**
     * 删除字符串中所有空白字符
     */
    @Nullable
    public static String deleteAny(@Nullable String inString, @Nullable String charsToDelete) {
        if (inString == null || charsToDelete == null) {
            return inString;
        }
        if (inString.isEmpty() || charsToDelete.isEmpty()) {
            return inString;
        }
        StringBuilder sb = new StringBuilder(inString.length());
        for (int i = 0; i < inString.length(); i++) {
            char c = inString.charAt(i);
            if (charsToDelete.indexOf(c) == -1) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 将字符串首字母大写
     */
    @Nullable
    public static String capitalize(@Nullable String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }

    /**
     * 将字符串首字母小写
     */
    @Nullable
    public static String uncapitalize(@Nullable String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return Character.toLowerCase(str.charAt(0)) + str.substring(1);
    }

    /**
     * 获取字符串的简单名称（去除包名）
     */
    @Nullable
    public static String getFilename(@Nullable String path) {
        if (path == null) {
            return null;
        }
        int separatorIndex = path.lastIndexOf('/');
        if (separatorIndex == -1) {
            separatorIndex = path.lastIndexOf('\\');
        }
        return separatorIndex != -1 ? path.substring(separatorIndex + 1) : path;
    }

    /**
     * 获取文件扩展名
     */
    @Nullable
    public static String getFilenameExtension(@Nullable String path) {
        if (path == null) {
            return null;
        }
        int extIndex = path.lastIndexOf('.');
        if (extIndex == -1) {
            return null;
        }
        int folderIndex = path.lastIndexOf('/');
        if (folderIndex > extIndex) {
            return null;
        }
        return path.substring(extIndex + 1);
    }

    /**
     * 去除文件扩展名
     */
    @Nullable
    public static String stripFilenameExtension(@Nullable String path) {
        if (path == null) {
            return null;
        }
        int extIndex = path.lastIndexOf('.');
        if (extIndex == -1) {
            return path;
        }
        int folderIndex = path.lastIndexOf('/');
        if (folderIndex > extIndex) {
            return path;
        }
        return path.substring(0, extIndex);
    }
}


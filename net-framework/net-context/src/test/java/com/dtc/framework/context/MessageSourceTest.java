package com.dtc.framework.context;

import com.dtc.framework.context.support.ResourceBundleMessageSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MessageSource 测试
 */
class MessageSourceTest {

    private ResourceBundleMessageSource messageSource;

    @BeforeEach
    void setUp() {
        messageSource = new ResourceBundleMessageSource();
        messageSource.setBasenames("messages");
        messageSource.setDefaultEncoding("UTF-8");
    }

    @Test
    void testGetMessageWithDefault() {
        String message = messageSource.getMessage(
            "test.key",
            null,
            "Default Message",
            Locale.ENGLISH
        );
        
        // 如果资源文件不存在，应该返回默认消息
        assertNotNull(message);
    }

    @Test
    void testGetMessageWithArgs() {
        String message = messageSource.getMessage(
            "test.key",
            new Object[]{"John", 30},
            "Hello {0}, you are {1} years old",
            Locale.ENGLISH
        );
        
        assertNotNull(message);
        // 如果资源文件存在，应该格式化参数
    }

    @Test
    void testGetMessageWithoutDefault() {
        // 如果消息不存在且没有默认值，应该抛出异常
        assertThrows(MessageSource.NoSuchMessageException.class, () -> {
            messageSource.getMessage("nonexistent.key", null, Locale.ENGLISH);
        });
    }

    @Test
    void testGetMessageWithResolvable() {
        MessageSource.MessageSourceResolvable resolvable = new MessageSource.MessageSourceResolvable() {
            @Override
            public String[] getCodes() {
                return new String[]{"test.key", "fallback.key"};
            }
            
            @Override
            public Object[] getArguments() {
                return new Object[]{"test"};
            }
            
            @Override
            public String getDefaultMessage() {
                return "Default";
            }
        };
        
        String message = messageSource.getMessage(resolvable, Locale.ENGLISH);
        assertNotNull(message);
    }
}


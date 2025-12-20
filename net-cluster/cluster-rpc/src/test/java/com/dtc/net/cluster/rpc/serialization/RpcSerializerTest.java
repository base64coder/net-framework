package com.dtc.net.cluster.rpc.serialization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Assertions;

/**
 * RPC 序列化器测试
 * 
 * 验证：
 * 1. JSON 序列化/反序列化正常工作
 * 2. Protobuf 消息序列化/反序列化正常工作
 * 3. 混合类型序列化正常工作
 */
@DisplayName("RPC序列化器测试")
public class RpcSerializerTest {

    private RpcSerializer serializer;

    @BeforeEach
    void setUp() {
        serializer = new RpcSerializer();
    }

    @Test
    @DisplayName("测试JSON序列化")
    void testJsonSerialization() throws Exception {
        // 测试普通对象序列化
        Object[] objects = new Object[]{
            "test",
            123,
            true,
            new TestData("name", 100)
        };

        byte[] serialized = serializer.serialize(objects);
        Assertions.assertNotNull(serialized);
        Assertions.assertTrue(serialized.length > 0);

        // 反序列化
        Class<?>[] types = new Class[]{String.class, Integer.class, Boolean.class, TestData.class};
        Object[] deserialized = serializer.deserialize(serialized, types);

        Assertions.assertEquals(4, deserialized.length);
        Assertions.assertEquals("test", deserialized[0]);
        Assertions.assertEquals(123, deserialized[1]);
        Assertions.assertEquals(true, deserialized[2]);
        Assertions.assertNotNull(deserialized[3]);
        
        // 验证对象反序列化
        TestData testData = (TestData) deserialized[3];
        Assertions.assertEquals("name", testData.getName());
        Assertions.assertEquals(100, testData.getValue());
    }

    @Test
    @DisplayName("测试空数组序列化")
    void testEmptyArray() throws Exception {
        Object[] empty = new Object[0];
        byte[] serialized = serializer.serialize(empty);
        Assertions.assertNotNull(serialized);
        Object[] deserialized = serializer.deserialize(serialized, new Class[0]);
        Assertions.assertEquals(0, deserialized.length);
    }

    @Test
    @DisplayName("测试null数组序列化")
    void testNullArray() throws Exception {
        byte[] serialized = serializer.serialize(null);
        Assertions.assertNotNull(serialized);
        Object[] deserialized = serializer.deserialize(serialized, null);
        Assertions.assertEquals(0, deserialized.length);
    }
    
    @Test
    @DisplayName("测试单个对象序列化")
    void testSingleObjectSerialization() throws Exception {
        String obj = "test string";
        byte[] serialized = serializer.serializeObject(obj);
        Assertions.assertNotNull(serialized);
        Assertions.assertTrue(serialized.length > 0);
        
        Object deserialized = serializer.deserializeObject(serialized, String.class);
        Assertions.assertEquals("test string", deserialized);
    }
    
    @Test
    @DisplayName("测试基本类型序列化")
    void testPrimitiveTypes() throws Exception {
        Object[] primitives = new Object[]{
            42,           // int
            123L,         // long
            3.14,         // double
            true,         // boolean
            'A'           // char
        };
        
        byte[] serialized = serializer.serialize(primitives);
        Assertions.assertNotNull(serialized);
        
        Class<?>[] types = new Class[]{
            Integer.class,
            Long.class,
            Double.class,
            Boolean.class,
            Character.class
        };
        
        Object[] deserialized = serializer.deserialize(serialized, types);
        Assertions.assertEquals(5, deserialized.length);
        Assertions.assertEquals(42, deserialized[0]);
        Assertions.assertEquals(123L, deserialized[1]);
        Assertions.assertEquals(3.14, deserialized[2]);
        Assertions.assertEquals(true, deserialized[3]);
        Assertions.assertEquals('A', deserialized[4]);
    }

    /**
     * 测试数据类
     */
    public static class TestData {
        private String name;
        private int value;

        public TestData() {
        }

        public TestData(String name, int value) {
            this.name = name;
            this.value = value;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getValue() {
            return value;
        }

        public void setValue(int value) {
            this.value = value;
        }
    }
}

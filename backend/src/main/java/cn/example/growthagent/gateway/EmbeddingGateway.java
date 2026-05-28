package cn.example.growthagent.gateway;

import java.util.List;

/**
 * 向量嵌入网关统一接口
 */
public interface EmbeddingGateway {

    /**
     * 生成文本的向量嵌入
     */
    List<float[]> embed(List<String> texts);

    /**
     * 获取向量维度
     */
    int dimensions();
}

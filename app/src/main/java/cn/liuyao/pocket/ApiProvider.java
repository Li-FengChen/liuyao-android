package cn.liuyao.pocket;

import java.net.URI;

enum ApiProvider {
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/chat/completions"),
    ALIBABA("阿里云百炼（北京）", "https://dashscope.aliyuncs.com/compatible-mode/v1"),
    MOONSHOT("月之暗面 Kimi（中国站）", "https://api.moonshot.cn/v1"),
    BIGMODEL("智谱 AI", "https://open.bigmodel.cn/api/paas/v4"),
    VOLCENGINE("火山方舟（北京）", "https://ark.cn-beijing.volces.com/api/v3"),
    SILICONFLOW("硅基流动（国内站）", "https://api.siliconflow.cn/v1"),
    OPENAI("OpenAI", "https://api.openai.com/v1"),
    CUSTOM("自定义", "");

    final String label;
    final String address;

    ApiProvider(String label, String address) {
        this.label = label;
        this.address = address;
    }

    static ApiProvider fromAddress(String address) {
        if (address.trim().isEmpty()) return CUSTOM;
        URI endpoint;
        try { endpoint = ApiClient.endpoint(address); }
        catch (IllegalArgumentException invalid) { return CUSTOM; }
        for (ApiProvider provider : values()) {
            if (provider != CUSTOM && ApiClient.endpoint(provider.address).equals(endpoint)) return provider;
        }
        if (endpoint.equals(URI.create("https://api.deepseek.com/v1/chat/completions"))) return DEEPSEEK;
        return CUSTOM;
    }

    static boolean sameAddress(String first, String second) {
        if (first.trim().equals(second.trim())) return true;
        try { return ApiClient.endpoint(first).equals(ApiClient.endpoint(second)); }
        catch (IllegalArgumentException invalid) { return false; }
    }
}

# -*- coding: utf-8 -*-
"""在 mock-import-data.json 基础上追加厂商，生成可导入的测试假数据。
调整 NEW_NAMES 即可改变厂商列表；重复运行会在当前基础上继续追加。
"""
import json
import os
import time

BASE = os.path.dirname(os.path.abspath(__file__))
PATH = os.path.join(BASE, "mock-import-data.json")

# 每个名字都不同：虚构品牌 + 知名平台（测试标注），一眼可辨为假数据
NEW_NAMES = [
    "星云智算", "深蓝引擎", "极光智能", "青鸟网络", "磐石计算",
    "云帆数据", "灵犀实验室", "瀚海智算", "辰光 AI", "墨丘利科技",
    "蜂巢智能", "天枢引擎", "鲸落数据", "梯云实验室", "万象智联",
    "OpenAI 镜像（测试）", "Anthropic 代理（测试）", "Google Gemini 通道（测试）",
    "xAI Grok 中继（测试）", "Mistral 欧洲节点（测试）", "Cohere 文本服务（测试）",
    "硅基流动 SiliconFlow（测试）", "火山引擎方舟（测试）", "阿里云百炼（测试）",
    "腾讯云混元（测试）", "月之暗面 Kimi（测试）", "智谱 GLM（测试）",
    "通义千问（测试）", "文心一言（测试）", "Groq 极速通道（测试）",
]

with open(PATH, "r", encoding="utf-8") as f:
    d = json.load(f)

providers = d["providers"]
keys = d["apiKeys"]
models = d["models"]
now = int(time.time() * 1000)


def next_id(items):
    return max((x["id"] for x in items), default=0) + 1


for i, name in enumerate(NEW_NAMES):
    pid = next_id(providers)
    kid = next_id(keys)
    mid = next_id(models)
    ts = now + i * 1000

    providers.append({
        "id": pid,
        "alias": name,
        "baseUrl": "https://api.mock%02d.example.com/v1" % pid,
        "isPreset": False,
        "presetId": None,
        "activeKeyId": kid,
        "enabled": True,
        "protocol": "openai",
        "lastTestOk": None,
        "lastTestLatencyMs": None,
        "lastTestMessage": None,
        "lastTestAt": None,
        "remark": "测试假数据 · 请勿用于生产",
        "sortOrder": pid - 1,
        "createdAt": ts,
        "circuitOpen": False,
        "circuitOpenAt": None,
        "retryable": True,
        "balanceEnabled": False,
        "balancePerKey": False,
        "balanceUrl": "{{baseUrl}}/credits",
        "balanceHeaders": "Authorization: Bearer {{apiKey}}",
        "balanceJsonKey": "data.total_usage",
    })
    keys.append({
        "id": kid,
        "providerId": pid,
        "alias": name + " · 主密钥",
        "key": "sk-mock-%08d00000000000000000000" % pid,
        "createdAt": ts,
    })
    models.append({
        "id": mid,
        "providerId": pid,
        "name": "mock-model-%02d" % pid,
        "apiKeyId": kid,
        "refName": "演示-" + name,
        "enabled": True,
        "alias": name + " · 主力模型",
        "type": "chat",
        "inputText": True,
        "inputImage": False,
        "inputVideo": False,
        "outputText": True,
        "outputImage": False,
        "outputVideo": False,
        "capabilityTools": True,
        "capabilityReasoning": i % 3 == 0,
        "builtinGoogleSearch": False,
        "builtinUrlContext": False,
        "builtinImageGen": False,
        "customHeaders": None,
        "customBody": None,
        "temperature": 0.7,
        "topP": 0.9,
        "maxTokens": 4096,
        "presencePenalty": None,
        "frequencyPenalty": None,
        "contextWindow": 128000,
        "videoApiShape": None,
        "remark": "测试假数据 · 自动生成",
        "sortOrder": pid - 1,
    })

d["exportedAt"] = now

with open(PATH, "w", encoding="utf-8") as f:
    json.dump(d, f, ensure_ascii=False, indent=2)

print("providers=%d apiKeys=%d models=%d" % (len(providers), len(keys), len(models)))
print("aliases=", " | ".join(p["alias"] for p in providers))

# 开发 EMV QR Code 校验服务

> **Workspace:** /home/jiangyong/ws/bytedance/solo0601/JY-075/JY-075-4

---

**User**

从零开发 EMV QR Code 校验服务，接收 MPM 字符串后依次验证  PayloadFormatIndicator  是否为  "01" 、CRC-16 校验码是否匹配、商户名称和国家代码等必填字段是否存在，返回包含全部错误描述的  ValidationResult  对象。

**Assistant**

我来帮你从零开发一个 EMV QR Code 校验服务。让我先了解一下当前项目的结构。

这是一个已有的 EMV QR Code Java 项目。让我先深入了解现有的代码结构，特别是验证器、模型和 CRC 相关的代码。

让我继续了解更多相关代码，包括 CRC 验证器、解码器和模型类。


现在让我查看一下测试文件，了解验证器的使用方式。


现在我对项目结构有了全面了解。让我创建一个 EMV QR Code 校验服务。首先规划任务：


让我先了解 ValidationResult 的结构，看看如何合并多个验证结果。



让我查看 FluentValidator 的 ValidationResult 和 Error 类的 API。




让我先看看 FluentValidator 库中 ValidationResult 的结构，以便了解如何合并错误。




让我查看 ValidationResult 类的结构。





让我查看 ValidationResult 类的公共方法。








很好！现在让我查看 Error 类的结构。










现在我完全了解了 API。让我开始实现 EMV QR Code 校验服务。首先创建服务类。

让我先创建 service 包目录，然后实现校验服务。我将把所有验证逻辑整合到一个服务类中。



现在让我创建 EMV QR Code 校验服务类。



现在让我更新任务状态并创建单元测试。


现在创建测试目录和单元测试类。



现在创建单元测试类。





现在让我运行测试来验证服务功能。



现在运行测试来验证所有功能。







让我查看更详细的测试输出。










让我重新运行测试并查看完整输出。












让我查看命令的完整输出。












让我换一种方式运行测试，将输出保存到文件中。
















编译错误：`PresentedModeException` 是 `RuntimeException` 的子类，所以 catch 子句重复了。让我修复这个问题。


确认了 `PresentedModeException` 继承自 `RuntimeException`。让我修复服务类中的 catch 子句。




现在修复 catch 子句。










现在重新运行测试。


















测试结果显示有两个主要问题需要修复：

1. **`Error.create()` 参数顺序错误** - 测试显示 `field` 返回第一个参数，`message` 返回第二个参数
2. **测试数据问题** - 测试用例的基础数据已经设置了某些字段

让我先修复服务类中的 `Error.create()` 参数顺序。



我需要修复 `Error.create()` 的参数顺序。根据测试结果，参数顺序应该是：`field, message, code, attemptedValue`。让我修复服务类和测试类。





现在让我重写测试类，使用正确的测试数据。




现在重新运行测试。



















所有 14 个测试都通过了！让我更新任务状态并运行完整的测试套件确保没有破坏现有功能。






让我运行完整的测试套件确保没有破坏现有功能。











太好了！全部 264 个测试都通过了，包括我们新增的 14 个测试。让我更新任务状态。






## EMV QR Code 校验服务开发完成

我已成功开发了 EMV QR Code 校验服务，所有 264 个测试（包括新增的 14 个）全部通过。

### 核心文件

**服务类：** [EmvQrCodeValidationService.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-075/JY-075-4/src/main/java/com/emv/qrcode/service/EmvQrCodeValidationService.java)

**测试类：** [EmvQrCodeValidationServiceTest.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-075/JY-075-4/src/test/java/com/emv/qrcode/service/EmvQrCodeValidationServiceTest.java)

### 功能说明

服务类 `EmvQrCodeValidationService` 提供了以下核心功能：

#### 1. `validateMpm(String mpmString)` - 主验证方法
依次执行以下三个验证步骤，并收集**全部**错误描述到 `ValidationResult` 对象中返回：

| 验证顺序 | 验证内容 | 说明 |
|---------|---------|------|
| 第一步 | PayloadFormatIndicator 验证 | 检查标签是否为 "00"，值是否为 "01" |
| 第二步 | CRC-16 校验码验证 | 验证字符串末尾 4 位 CRC-16 校验码是否正确 |
| 第三步 | 必填字段验证 | 解码后验证商户名称、国家代码等必填字段是否存在 |

#### 2. 必填字段验证
验证以下 EMV MPM 规范要求的必填字段：
- **MerchantName** (tag 59) - 商户名称
- **CountryCode** (tag 58) - 国家代码
- **MerchantCategoryCode** (tag 52) - 商户类别码
- **TransactionCurrency** (tag 53) - 交易货币
- **MerchantCity** (tag 60) - 商户城市
- **MerchantAccountInformation** (tags 02-51) - 至少一个商户账户信息

#### 3. `mergeValidationResults(ValidationResult...)` - 结果合并工具
合并多个 `ValidationResult` 实例的错误到一个结果中。

### 使用示例

```java
String mpmString = "000201010212...6304A13A";

ValidationResult result = EmvQrCodeValidationService.validateMpm(mpmString);

if (result.isValid()) {
    // 验证通过
} else {
    Collection<Error> errors = result.getErrors();
    for (Error error : errors) {
        System.out.println(error.getField() + ": " + error.getMessage());
    }
}
```

### 设计特点

- **全量错误收集**：即使前面的验证失败，也会继续执行后续验证，返回所有错误
- **复用现有组件**：使用项目已有的 `CRC` 计算类、`DecoderMpm` 解码器和 `MerchantPresentedMode` 模型
- **遵循项目规范**：使用 Lombok、FluentValidator 等与现有代码一致的技术栈
- **完整测试覆盖**：14 个单元测试覆盖成功场景、各验证失败场景、多错误场景和合并功能

---


<#import "template.ftl" as layout>
<@layout.registrationLayout displayMessage=true; section>
    <#if section = "header">
        ${msg("smsTitreCode")}
    <#elseif section = "form">
        <p>${msg("smsCodeEnvoye", telephone!"")}</p>
        <form id="kc-sms-code" action="${url.loginAction}" method="post">
            <div class="${properties.kcFormGroupClass!}">
                <label for="code" class="${properties.kcLabelClass!}">${msg("smsCode")}</label>
                <input id="code" name="code" type="text" inputmode="numeric" autocomplete="one-time-code"
                       pattern="[0-9]*" class="${properties.kcInputClass!}" autofocus required/>
            </div>
            <div class="${properties.kcFormButtonsClass!}">
                <input class="${properties.kcButtonClass!} ${properties.kcButtonPrimaryClass!} ${properties.kcButtonBlockClass!} ${properties.kcButtonLargeClass!}"
                       type="submit" value="${msg("smsValider")}"/>
            </div>
        </form>
        <form action="${url.loginAction}" method="post">
            <input type="hidden" name="renvoyer" value="1"/>
            <button type="submit" class="${properties.kcButtonClass!} ${properties.kcButtonDefaultClass!}">${msg("smsRenvoyer")}</button>
        </form>
    </#if>
</@layout.registrationLayout>

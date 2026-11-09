<#import "template.ftl" as layout>
<@layout.registrationLayout displayMessage=true; section>
    <#if section = "header">
        ${msg("smsTitre")}
    <#elseif section = "form">
        <form id="kc-sms-telephone" action="${url.loginAction}" method="post">
            <div class="${properties.kcFormGroupClass!}">
                <label for="telephone" class="${properties.kcLabelClass!}">${msg("smsTelephone")}</label>
                <input id="telephone" name="telephone" type="tel" inputmode="tel" autocomplete="tel"
                       placeholder="07 00 00 00 00" class="${properties.kcInputClass!}" autofocus required/>
            </div>
            <div class="${properties.kcFormButtonsClass!}">
                <input class="${properties.kcButtonClass!} ${properties.kcButtonPrimaryClass!} ${properties.kcButtonBlockClass!} ${properties.kcButtonLargeClass!}"
                       type="submit" value="${msg("smsRecevoirCode")}"/>
            </div>
        </form>
    </#if>
</@layout.registrationLayout>

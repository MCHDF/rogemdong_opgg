@import moe.mchdf.web.Model.Account
@param Account account
@param int size
<span class="face" style="--s:${size}px" aria-hidden="true">${account.initial()}@if(account.avatarUrl() != null)<img src="${account.avatarUrl()}" alt="" width="${size}" height="${size}" onerror="this.remove()">@endif</span>

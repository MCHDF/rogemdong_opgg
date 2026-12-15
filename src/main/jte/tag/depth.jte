@import moe.mchdf.web.Names
@param int depth
@param boolean big = false
<span class="depth z-${Names.Zone.of(depth).css} ${big ? "big" : ""}" title="${Names.Zone.of(depth).label}">D${depth}</span>

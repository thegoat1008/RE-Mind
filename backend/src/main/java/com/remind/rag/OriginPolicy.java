package com.remind.rag;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Exact origins only. The same allowlist is used by the controller and CORS.
 * Optionally (local demos on any Wi-Fi) also accepts http origins whose host is a literal private-network
 * IPv4 address or localhost on the listed frontend ports. Host names are never resolved for this check.
 */
public final class OriginPolicy {
    private final List<String> allowed;
    private final Set<Integer> privateNetworkPorts;
    public OriginPolicy(String origins) { this(origins, ""); }
    public OriginPolicy(String origins, String privateNetworkPorts) {
        allowed=Arrays.stream(origins.split(",")).map(String::strip).filter(v->!v.isEmpty()).distinct().toList();
        if(allowed.stream().anyMatch(v->!valid(v))) throw new IllegalArgumentException("RAG_ALLOWED_ORIGINS must contain exact HTTP(S) origins without paths");
        this.privateNetworkPorts=Arrays.stream(privateNetworkPorts.split(",")).map(String::strip).filter(v->!v.isEmpty())
            .map(OriginPolicy::port).collect(Collectors.toUnmodifiableSet());
    }
    public List<String> allowedOrigins() { return allowed; }
    public Set<Integer> privateNetworkPorts() { return privateNetworkPorts; }
    public void check(HttpServletRequest request) {
        String origin=request.getHeader("Origin");
        if(origin!=null) {
            if(!valid(origin)) throw denied();
            if(allowed.contains(origin)) return;
            URI uri=URI.create(origin);
            if(isPrivateNetworkOrigin(uri)) return;
            int port=uri.getPort()<0?(uri.getScheme().equals("https")?443:80):uri.getPort();
            if(uri.getScheme().equals(request.getScheme()) && uri.getHost().equalsIgnoreCase(request.getServerName())
                && port==request.getServerPort() && !"cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))) return;
            throw denied();
        }
        if("cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))) throw denied();
    }
    private boolean isPrivateNetworkOrigin(URI uri) {
        if(privateNetworkPorts.isEmpty() || !"http".equals(uri.getScheme()) || !privateNetworkPorts.contains(uri.getPort())) return false;
        String host=uri.getHost();
        if("localhost".equalsIgnoreCase(host)) return true;
        int[] ip=ipv4(host);
        if(ip==null) return false;
        return ip[0]==10 || ip[0]==127 || (ip[0]==172 && ip[1]>=16 && ip[1]<=31) || (ip[0]==192 && ip[1]==168);
    }
    /** Literal dotted IPv4 only (no shorthand, no leading zeros); null otherwise. */
    private static int[] ipv4(String host) {
        String[] parts=host.split("\\.", -1);
        if(parts.length!=4) return null;
        int[] ip=new int[4];
        for(int i=0;i<4;i++) {
            String p=parts[i];
            if(p.isEmpty() || p.length()>3 || !p.chars().allMatch(Character::isDigit) || (p.length()>1 && p.charAt(0)=='0')) return null;
            ip[i]=Integer.parseInt(p);
            if(ip[i]>255) return null;
        }
        return ip;
    }
    private static int port(String value) {
        try {
            int port=Integer.parseInt(value);
            if(port>=1 && port<=65535) return port;
        } catch(NumberFormatException ignored) { }
        throw new IllegalArgumentException("rag.private-network-ports must be a comma-separated list of ports");
    }
    private static boolean valid(String value) {
        try {
            URI uri=URI.create(value);
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) && uri.getHost()!=null
                && uri.getUserInfo()==null && uri.getRawQuery()==null && uri.getRawFragment()==null
                && (uri.getRawPath()==null || uri.getRawPath().isEmpty());
        } catch(IllegalArgumentException e) { return false; }
    }
    private static Problem denied() { return new Problem(403,"ORIGIN_DENIED","허용된 앱 화면에서 요청해 주세요.",false); }
}

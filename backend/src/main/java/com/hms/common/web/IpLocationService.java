package com.hms.common.web;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
@Service
public class IpLocationService {
  private final String baseUrl; private final RestClient client;
  public IpLocationService(@Value("${hms.geoip.base-url:}") String baseUrl) { this.baseUrl=baseUrl==null?"":baseUrl.trim(); this.client=RestClient.create(); }
  public String resolve(String ip) {
    if (ip==null||ip.isBlank()) return "Location unavailable";
    try { InetAddress a=InetAddress.getByName(ip); if(a.isLoopbackAddress()) return "Localhost"; if(isPrivate(a)||a.isLinkLocalAddress()) return "Private Network"; }
    catch(UnknownHostException | IllegalArgumentException e){ return "Location unavailable"; }
    if(baseUrl.isBlank()) return "Location unavailable";
    try { GeoIpResponse r=client.get().uri(URI.create(baseUrl+(baseUrl.endsWith("/")?"":"/")+ip)).retrieve().body(GeoIpResponse.class); if(r==null)return "Location unavailable"; String s=String.join(", ",r.city==null?"":r.city,r.state==null?"":r.state,r.country==null?"":r.country).replaceAll("(^, |, $|, , )",""); return s.isBlank()?"Location unavailable":s; } catch(RuntimeException e){ return "Location unavailable"; }
  }
  private static boolean isPrivate(InetAddress a) { byte[] b=a.getAddress(); if(b.length==4) return (b[0]&255)==10 || ((b[0]&255)==172 && (b[1]&255)>=16 && (b[1]&255)<=31) || ((b[0]&255)==192 && (b[1]&255)==168); return (b[0]&255)==0xfc || (b[0]&255)==0xfd; }
  public static class GeoIpResponse { public String city; public String state; public String country; }
}

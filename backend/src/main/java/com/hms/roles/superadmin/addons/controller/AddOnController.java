package com.hms.roles.superadmin.addons.controller;
import java.util.UUID; import jakarta.validation.Valid; import org.springframework.http.HttpStatus; import org.springframework.http.ResponseEntity; import org.springframework.web.bind.annotation.*; import com.hms.common.response.*; import com.hms.roles.superadmin.addons.dto.*; import com.hms.roles.superadmin.addons.service.AddOnService;
@RestController @RequestMapping("/api/v1/add-ons") public class AddOnController { private final AddOnService service; public AddOnController(AddOnService service){this.service=service;}
 @GetMapping public ResponseEntity<ApiResponse<PageResponse<AddOnResponse>>> list(@RequestParam(name="status", required=false) String status,@RequestParam(name="page", defaultValue="0") int page,@RequestParam(name="size", defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success(service.list(status,page,size),"Add-ons retrieved",null));}
 @GetMapping("/{id}") public ResponseEntity<ApiResponse<AddOnResponse>> get(@PathVariable UUID id){return ResponseEntity.ok(ApiResponse.success(service.get(id),"Add-on retrieved",null));}
 @PostMapping public ResponseEntity<ApiResponse<AddOnResponse>> create(@Valid @RequestBody AddOnRequest request){return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request),"Add-on created",null));}
 @PutMapping("/{id}") public ResponseEntity<ApiResponse<AddOnResponse>> update(@PathVariable UUID id,@Valid @RequestBody AddOnRequest request){return ResponseEntity.ok(ApiResponse.success(service.update(id,request),"Add-on updated",null));}
 @DeleteMapping("/{id}") public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id){service.delete(id); return ResponseEntity.ok(ApiResponse.success(null,"Add-on removed",null));}
}

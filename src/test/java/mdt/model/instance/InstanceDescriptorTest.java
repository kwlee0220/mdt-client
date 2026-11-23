package mdt.model.instance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import mdt.model.MDTModelSerDe;
import mdt.model.sm.info.MDTAssetType;


/**
 * {@link InstanceDescriptor}의 JSON 직렬화 테스트.
 */
public class InstanceDescriptorTest {
	private static InstanceDescriptor descriptor() {
		InstanceDescriptor desc = new InstanceDescriptor();
		desc.setId("panda01");
		desc.setAasId("urn:aas:panda01");
		desc.setAssetType(MDTAssetType.Machine);
		desc.setStatus(MDTInstanceStatus.RUNNING);
		desc.setBaseEndpoint("https://host:19051/api/v3.0");
		return desc;
	}

	@Test
	public void operationControlEndpointRoundTrip() throws Exception {
		InstanceDescriptor desc = descriptor();
		desc.setOperationControlEndpoint("https://host:19081");

		String json = MDTModelSerDe.toJsonString(desc);
		assertEquals("https://host:19081", MDTModelSerDe.getJsonMapper().readTree(json)
															.get("operationControlEndpoint").asText(), json);

		InstanceDescriptor read = MDTModelSerDe.readValue(json, InstanceDescriptor.class);
		assertEquals("https://host:19081", read.getOperationControlEndpoint());
		assertEquals("https://host:19051/api/v3.0", read.getBaseEndpoint());
	}

	@Test
	public void missingOperationControlEndpointIsNull() throws Exception {
		// 예전 매니저의 응답에는 필드가 없다.
		String json = "{\"id\":\"panda01\",\"aasId\":\"urn:aas:panda01\",\"assetType\":\"Machine\","
						+ "\"status\":\"RUNNING\",\"baseEndpoint\":\"https://host:19051/api/v3.0\"}";
		assertNull(MDTModelSerDe.readValue(json, InstanceDescriptor.class).getOperationControlEndpoint());

		String written = MDTModelSerDe.toJsonString(descriptor());
		assertTrue(MDTModelSerDe.getJsonMapper().readTree(written).get("operationControlEndpoint").isNull(), written);
	}
}

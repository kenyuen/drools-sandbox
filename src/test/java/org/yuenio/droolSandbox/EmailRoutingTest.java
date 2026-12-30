package org.yuenio.droolSandbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.yuenio.droolSandbox.model.Email;
import org.yuenio.droolSandbox.model.RoutingRule;
import org.yuenio.droolSandbox.repo.DroolRoutingRulesRepo;
import org.yuenio.droolSandbox.service.EmailService;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EmailRoutingTest {

	private static final HttpClient HTTP = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	@LocalServerPort
	private int port;

	@Autowired
	private EmailService emailService;

	@Autowired
	private DroolRoutingRulesRepo routingRulesRepo;

	@BeforeEach
	void clearRules() {
		routingRulesRepo.deleteAll();
	}

	@Test
	void staticRulesAssignTeamBySubject() {
		assertEquals("Team_A", emailService.getAssignmentForEmail(email("Team A")).getTeamAssigned());
		assertEquals("Team_B", emailService.getAssignmentForEmail(email("Team B")).getTeamAssigned());
		assertNull(emailService.getAssignmentForEmail(email("Other")).getTeamAssigned());
	}

	@Test
	void databaseRulesAssignTeamThroughTemplate() throws Exception {
		routingRulesRepo.save(rule("Billing", "Team_Billing"));
		routingRulesRepo.save(rule("Support", "Team_Support"));

		assertEquals("Team_Billing", emailService.getAssignmentForEmailV2(email("Billing")).getTeamAssigned());
		assertEquals("Team_Support", emailService.getAssignmentForEmailV2(email("Support")).getTeamAssigned());
		assertNull(emailService.getAssignmentForEmailV2(email("Other")).getTeamAssigned());
	}

	@Test
	void ruleAddedOverHttpIsListedAndApplied() throws Exception {
		HttpResponse<String> added = post("/routingRule", """
				{"ifcondition": "e : Email(subject == \\"Sales\\")",
				 "thencondition": "e.setTeamAssigned(\\"Team_Sales\\")", "version": 1}
				""");
		assertEquals(200, added.statusCode(), added.body());

		HttpResponse<String> listed = get("/routingRules");
		assertEquals(200, listed.statusCode());
		assertTrue(listed.body().contains("Team_Sales"), listed.body());

		HttpResponse<String> assigned = post("/getAssignment", "{\"subject\": \"Sales\"}");
		assertEquals(200, assigned.statusCode(), assigned.body());
		assertTrue(assigned.body().contains("\"teamAssigned\":\"Team_Sales\""), assigned.body());
	}

	@Test
	void h2ConsoleIsAvailable() throws Exception {
		assertEquals(200, get("/h2-console/").statusCode());
	}

	private HttpResponse<String> get(String path) throws Exception {
		return HTTP.send(request(path).build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path, String json) throws Exception {
		return HTTP.send(request(path).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
	}

	private static Email email(String subject) {
		Email email = new Email();
		email.setSubject(subject);
		return email;
	}

	private static RoutingRule rule(String subject, String team) {
		RoutingRule rule = new RoutingRule();
		rule.setIfcondition("e : Email(subject == \"" + subject + "\")");
		rule.setThencondition("e.setTeamAssigned(\"" + team + "\")");
		return rule;
	}

}

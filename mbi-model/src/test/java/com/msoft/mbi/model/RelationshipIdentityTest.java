package com.msoft.mbi.model;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class RelationshipIdentityTest {
    @Test void grantsUseCompositeIdentityWithoutDereferencingRelationships() {
        var user = BIUserIndEntity.builder().userId(1).indicatorId(2).build();
        var duplicate = BIUserIndEntity.builder().userId(1).indicatorId(2).build();
        var different = BIUserIndEntity.builder().userId(1).indicatorId(3).build();
        assertEquals(user, duplicate); assertNotEquals(user, different);
        assertEquals(2, new HashSet<>(List.of(user, duplicate, different)).size());
        assertNotEquals(new BIUserIndEntity(), new BIUserIndEntity());
        var group = BIUserGroupIndEntity.builder().userGroupId(1).indicatorId(2).build();
        var sameGroup = BIUserGroupIndEntity.builder().userGroupId(1).indicatorId(2).build();
        assertEquals(group, sameGroup); assertEquals(group.hashCode(), sameGroup.hashCode());
    }
    @Test void addingACompanyPreservesBothSidesAndDoesNotDuplicateTheMembership() {
        var company = BICompanyEntity.builder().id(1).build();
        var existing = BIUserGroupEntity.builder().id(2).build();
        company.setBiUserGroups(new ArrayList<>(List.of(existing)));
        var added = BIUserGroupEntity.builder().id(3).build();
        added.addCompany(company); added.addCompany(company);
        assertEquals(List.of(existing, added), company.getBiUserGroups());
        assertEquals(List.of(company), added.getBiCompanies());
    }
}

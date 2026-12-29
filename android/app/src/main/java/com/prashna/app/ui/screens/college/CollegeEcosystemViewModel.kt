package com.prashna.app.ui.screens.college

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.Validators
import com.prashna.app.domain.model.AcademicYear
import com.prashna.app.domain.model.College
import com.prashna.app.domain.model.Course
import com.prashna.app.domain.model.Department
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.repository.CollegeEcosystemRepository
import com.prashna.app.domain.repository.VerificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CollegeEcosystemUiState(
    val colleges: List<College> = emptyList(),
    val departments: List<Department> = emptyList(),
    val courses: List<Course> = emptyList(),
    val selectedCollege: College? = null,
    val selectedDepartment: Department? = null,
    val selectedCourse: Course? = null,
    val selectedAcademicYear: AcademicYear = AcademicYear.YEAR_1,
    val fullName: String = "",
    val rollNumber: String = "",
    val designation: String = "",
    val employeeId: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val completedProfile: UserProfile? = null,
)

@HiltViewModel
class CollegeEcosystemViewModel @Inject constructor(
    private val ecosystemRepository: CollegeEcosystemRepository,
    private val verificationRepository: VerificationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CollegeEcosystemUiState())
    val uiState: StateFlow<CollegeEcosystemUiState> = _uiState.asStateFlow()

    fun loadColleges() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = ecosystemRepository.fetchActiveColleges()) {
                is AppResult.Success -> _uiState.update { it.copy(colleges = result.data, isLoading = false) }
                is AppResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = result.error.userMessage) }
            }
        }
    }

    fun selectCollege(college: College) {
        _uiState.update {
            it.copy(
                selectedCollege = college,
                selectedDepartment = null,
                selectedCourse = null,
                departments = emptyList(),
                courses = emptyList(),
            )
        }
        loadDepartments(college.collegeId)
    }

    fun loadDepartments(collegeId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = ecosystemRepository.fetchDepartmentsForCollege(collegeId)) {
                is AppResult.Success -> _uiState.update { it.copy(departments = result.data, isLoading = false) }
                is AppResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = result.error.userMessage) }
            }
        }
    }

    fun selectDepartment(department: Department) {
        val collegeId = _uiState.value.selectedCollege?.collegeId ?: department.collegeId
        _uiState.update {
            it.copy(selectedDepartment = department, selectedCourse = null, courses = emptyList())
        }
        loadCourses(collegeId, department.departmentId)
    }

    fun loadCourses(collegeId: String, departmentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = ecosystemRepository.fetchCoursesForDepartment(collegeId, departmentId)) {
                is AppResult.Success -> _uiState.update { it.copy(courses = result.data, isLoading = false) }
                is AppResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = result.error.userMessage) }
            }
        }
    }

    fun selectCourse(course: Course) {
        _uiState.update { it.copy(selectedCourse = course) }
    }

    fun selectAcademicYear(year: AcademicYear) {
        _uiState.update { it.copy(selectedAcademicYear = year) }
    }

    fun updateStudentDetails(fullName: String, rollNumber: String) {
        _uiState.update { it.copy(fullName = fullName, rollNumber = rollNumber, errorMessage = null) }
    }

    fun updateFacultyDetails(fullName: String, designation: String, employeeId: String) {
        _uiState.update {
            it.copy(fullName = fullName, designation = designation, employeeId = employeeId, errorMessage = null)
        }
    }

    fun submitStudentOnboarding() {
        val s = _uiState.value
        val nameCheck = Validators.validateDisplayName(s.fullName)
        if (!nameCheck.isValid) {
            _uiState.update { it.copy(errorMessage = nameCheck.errorOrNull) }
            return
        }
        val dept = s.selectedDepartment ?: run {
            _uiState.update { it.copy(errorMessage = "Select your department.") }
            return
        }
        val course = s.selectedCourse ?: run {
            _uiState.update { it.copy(errorMessage = "Select your course.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (
                val res = verificationRepository.completeStudentOnboarding(
                    fullName = s.fullName,
                    departmentId = dept.departmentId,
                    courseId = course.courseId,
                    academicYear = s.selectedAcademicYear,
                    rollNumber = s.rollNumber,
                )
            ) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, completedProfile = res.data) }
                is AppResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = res.error.userMessage) }
            }
        }
    }

    fun submitFacultyOnboarding(credentialStoragePath: String = "") {
        val s = _uiState.value
        val nameCheck = Validators.validateDisplayName(s.fullName)
        val desigCheck = Validators.validateDesignation(s.designation)
        if (!nameCheck.isValid || !desigCheck.isValid) {
            _uiState.update { it.copy(errorMessage = nameCheck.errorOrNull ?: desigCheck.errorOrNull) }
            return
        }
        val dept = s.selectedDepartment ?: run {
            _uiState.update { it.copy(errorMessage = "Select your department.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (
                val res = verificationRepository.submitFacultyOnboarding(
                    fullName = s.fullName,
                    departmentId = dept.departmentId,
                    designation = s.designation,
                    employeeId = s.employeeId,
                    credentialStoragePath = credentialStoragePath,
                )
            ) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, completedProfile = res.data) }
                is AppResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = res.error.userMessage) }
            }
        }
    }
}
